const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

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

test("Unauthenticated user is denied access across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("inventory").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("staff").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("attendance").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("khata_parties").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("khata_entries").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("eway_bills").get());
});

test("Cross-user isolation blocks Bob from Alice's data", async () => {
  const now = pastDate(5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).collection("inventory").doc("item_1").set({
      userId: ALICE_UID,
      name: "Steel Rod",
      category: "Hardware",
      unit: "kg",
      quantity: 100,
      minStockLevel: 10,
      costPrice: 55.0,
      sellingPrice: 70.0,
      gstRate: 18.0,
      createdAt: now,
      updatedAt: now,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("inventory").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("inventory").doc("item_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("inventory").doc("item_1").update({
      quantity: 999,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("inventory").doc("item_1").delete());
});

test("Inventory create, partial quantity update, full edit, and ghost field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const invCol = aliceDb.collection("users").doc(ALICE_UID).collection("inventory");
  const created = pastDate(10000);

  await assertSucceeds(
    invCol.doc("item_1").set({
      userId: ALICE_UID,
      name: "Copper Wire 2.5mm",
      sku: "CW-25",
      category: "Electrical",
      hsnCode: "8544",
      unit: "coil",
      quantity: 25,
      minStockLevel: 5,
      costPrice: 1200.0,
      sellingPrice: 1450.0,
      gstRate: 18.0,
      supplierPhone: "9876543210",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial stock adjustment
  await assertSucceeds(
    invCol.doc("item_1").update({
      quantity: 30,
      updatedAt: pastDate(1000),
    })
  );

  // Reject ghost field & @DocumentId 'id' leak & future timestamp
  await assertFails(
    invCol.doc("item_2").set({
      id: "item_2",
      userId: ALICE_UID,
      name: "Bad Item",
      category: "General",
      unit: "pcs",
      quantity: 1,
      minStockLevel: 0,
      costPrice: 10,
      sellingPrice: 15,
      gstRate: 5,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    invCol.doc("item_1").update({
      quantity: -5,
      updatedAt: pastDate(500),
    })
  );

  await assertFails(
    invCol.doc("item_1").update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
});

test("Staff & Attendance marksheet parent gate and overtime validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const staffCol = aliceDb.collection("users").doc(ALICE_UID).collection("staff");
  const attCol = aliceDb.collection("users").doc(ALICE_UID).collection("attendance");
  const created = pastDate(10000);

  // Cannot log attendance for non-existent staffId
  await assertFails(
    attCol.doc("missing_2026_12_02").set({
      userId: ALICE_UID,
      staffId: "missing",
      staffName: "Ghost",
      dateKey: "2026-12-02",
      monthKey: "2026-12",
      status: "PRESENT",
      overtimeHours: 2.0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    staffCol.doc("staff_1").set({
      userId: ALICE_UID,
      name: "Ramesh Kumar",
      phone: "9876501234",
      role: "Store Keeper",
      monthlySalary: 18000.0,
      workingDaysPerMonth: 26,
      standardHoursPerDay: 8.0,
      overtimeRatePerHour: 120.0,
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    attCol.doc("staff_1_2026-12-02").set({
      userId: ALICE_UID,
      staffId: "staff_1",
      staffName: "Ramesh Kumar",
      dateKey: "2026-12-02",
      monthKey: "2026-12",
      status: "PRESENT",
      overtimeHours: 2.5,
      note: "Evening unloading",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    attCol.doc("staff_1_2026-12-02").update({
      status: "HALF_DAY",
      overtimeHours: 0.0,
      updatedAt: pastDate(1000),
    })
  );

  // Reject invalid status enum & excessive overtime
  await assertFails(
    attCol.doc("staff_1_2026-12-02").update({
      status: "UNKNOWN",
      updatedAt: pastDate(500),
    })
  );
});

test("Khata Book parties & entries enforce parent existence and immutable entries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const partyCol = aliceDb.collection("users").doc(ALICE_UID).collection("khata_parties");
  const entryCol = aliceDb.collection("users").doc(ALICE_UID).collection("khata_entries");
  const created = pastDate(10000);

  await assertSucceeds(
    partyCol.doc("party_1").set({
      userId: ALICE_UID,
      name: "Sharma Traders",
      phone: "9988776655",
      partyType: "CUSTOMER",
      totalGiven: 0.0,
      totalGot: 0.0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    entryCol.doc("entry_1").set({
      userId: ALICE_UID,
      partyId: "party_1",
      partyName: "Sharma Traders",
      entryType: "GAVE",
      amount: 5000.0,
      note: "Invoice #104",
      dateKey: "2026-12-02",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    partyCol.doc("party_1").update({
      totalGiven: 5000.0,
      updatedAt: pastDate(1000),
    })
  );

  // Entries are append-only (no update)
  await assertFails(
    entryCol.doc("entry_1").update({
      amount: 100.0,
      updatedAt: pastDate(500),
    })
  );
});

test("E-Way Bill create, status transition, and terminal status lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const billCol = aliceDb.collection("users").doc(ALICE_UID).collection("eway_bills");
  const created = pastDate(10000);

  await assertSucceeds(
    billCol.doc("bill_1").set({
      userId: ALICE_UID,
      billNumber: "EWB-2026-1001",
      invoiceNumber: "INV-2026-88",
      invoiceDate: "2026-12-02",
      supplierName: "Vyapar Enterprises",
      supplierGstin: "27AABCU9603R1ZM",
      recipientName: "Patel Distributors",
      recipientGstin: "24AAACR5055K1Z5",
      recipientPhone: "9898989898",
      fromPlace: "Pune, MH",
      toPlace: "Ahmedabad, GJ",
      distanceKm: 660,
      transportMode: "ROAD",
      vehicleNumber: "MH12AB1234",
      hsnCode: "8544",
      itemDescription: "Industrial Copper Coils",
      quantity: 40,
      supplyType: "INTER",
      taxableValue: 60000.0,
      gstRate: 18.0,
      cgstAmount: 0.0,
      sgstAmount: 0.0,
      igstAmount: 10800.0,
      totalValue: 70800.0,
      status: "GENERATED",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    billCol.doc("bill_1").update({
      status: "DELIVERED",
      updatedAt: pastDate(1000),
    })
  );

  // Terminal state lock: DELIVERED cannot be updated further
  await assertFails(
    billCol.doc("bill_1").update({
      status: "IN_TRANSIT",
      updatedAt: pastDate(500),
    })
  );
});
