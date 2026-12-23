const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

const pastDate = (offsetMs = 5000) => new Date(Date.now() - offsetMs);

test("Unauthenticated user cannot read or write any user collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("memories").doc("m1").set({
      title: "Nope",
      content: "Unauthorized",
      category: "NOTE",
      tags: [],
      pinned: false,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Owner can create, list, update, and delete MemoryItem matching Kotlin payload", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);
  const memRef = db.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1");

  await assertSucceeds(
    memRef.set({
      title: "Morning brief preference",
      content: "Deliver Bengali summary at 8 AM",
      category: "PREFERENCE",
      tags: ["daily", "bengali"],
      pinned: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(db.collection("users").doc(ALICE_UID).collection("memories").get());

  await assertSucceeds(
    memRef.update({
      pinned: false,
      content: "Deliver Bengali & English summary at 8 AM",
      updatedAt: pastDate(1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    memRef.update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Reject extra @DocumentId key `id`
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("memories").doc("mem_bad").set({
      id: "mem_bad",
      title: "Bad",
      content: "Has id field",
      category: "NOTE",
      tags: [],
      pinned: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("memories").doc("mem_future").set({
      title: "Future",
      content: "Clock spoof",
      category: "NOTE",
      tags: [],
      pinned: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(memRef.delete());
});

test("Cross-user isolation blocks Bob from reading or modifying Alice data", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(8000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set({
      title: "Draft YouTube script",
      details: "Bengali tech briefing",
      priority: "HIGH",
      status: "PENDING",
      category: "TASK",
      repeatRule: "",
      dueEpochMs: Date.now() + 3600000,
      overnightAllowed: true,
      lastResult: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      status: "COMPLETED",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").delete());
});

test("Owner can manage chats, workflows, studio, providers, and audit entries", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(5000);
  const userRef = db.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    userRef.set({
      displayName: "Itachi Operator",
      preferredLanguage: "bn",
      cloudSyncEnabled: true,
      dailyRequestLimit: 200,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    userRef.collection("chats").doc("msg_1").set({
      conversationId: "default",
      role: "USER",
      text: "হ্যালো ইতাচি",
      path: "FAST",
      agentId: "cortex",
      modelUsed: "gemini-4-hydrogen",
      language: "bn",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    userRef.collection("workflows").doc("wf_1").set({
      name: "Weekday Briefing",
      description: "Summarize tasks and notes",
      trigger: "08:00 Weekdays",
      steps: ["Read pending tasks", "Draft Bengali summary"],
      requiredPermissions: ["NOTIFICATIONS"],
      requiresApproval: false,
      paused: false,
      kind: "WORKFLOW",
      lastResult: "",
      attemptedCount: 0,
      completedCount: 0,
      pendingApprovals: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    userRef.collection("studio").doc("st_1").set({
      domain: "RESEARCH",
      title: "Android 16 Accessibility limits",
      body: "Summary of platform APIs",
      status: "DRAFT",
      verifiedFacts: "Requires user opt-in.",
      estimates: "Low battery impact.",
      hypotheses: "Fast local shortcuts reduce latency.",
      missingInfo: "OEM background kill behavior varies.",
      checklist: ["Review official docs"],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    userRef.collection("providers").doc("prov_1").set({
      name: "Gemini AI Logic",
      kind: "GEMINI_AI_LOGIC",
      baseUrl: "",
      modelName: "gemini-4-hydrogen",
      enabled: true,
      priority: 1,
      lastLatencyMs: 850,
      lastStatus: "OK",
      requiresPaidWarning: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    userRef.collection("audit").doc("log_1").set({
      module: "GUARDIAN",
      action: "System initialized",
      riskLevel: "LOW",
      status: "EXECUTED",
      reason: "User signed in with Google",
      verified: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject ghost field injection on shadow update
  await assertFails(
    userRef.collection("providers").doc("prov_1").update({
      apiKey: "should-never-exist",
      updatedAt: pastDate(500),
    })
  );
});

test("Reject invalid document IDs and out-of-range fields", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(5000);
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("audit").doc("bad id with spaces").set({
      module: "TEST",
      action: "Invalid ID",
      riskLevel: "LOW",
      status: "FAILED",
      reason: "",
      verified: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    db.collection("users").doc(ALICE_UID).set({
      displayName: "Bad Limit",
      preferredLanguage: "bn",
      cloudSyncEnabled: true,
      dailyRequestLimit: 999999,
      createdAt: created,
      updatedAt: created,
    })
  );
});
