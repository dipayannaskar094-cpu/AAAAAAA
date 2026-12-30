const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_EMAIL = "dipayannaskar094@gmail.com";
const ADMIN_UID = "admin_owner_001";
const OTHER_UID = "other_user_999";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function unverifiedAdminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
}

function otherUserContext() {
  return testEnv.authenticatedContext(OTHER_UID, {
    email: "stranger@example.com",
    email_verified: true,
  });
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user denied on all collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("rooms").get());
  await assertFails(db.collection("tenants").get());
  await assertFails(db.collection("payments").get());
  await assertFails(db.collection("expenses").get());
  await assertFails(db.collection("audit_logs").get());
});

test("Email spoofing (unverified admin email) denied", async () => {
  const db = unverifiedAdminContext().firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(db.collection("rooms").get());
  await assertFails(
    db.collection("rooms").doc("room_101").set({
      roomNumber: "101",
      floor: 1,
      monthlyRent: 6500,
      occupancyStatus: "VACANT",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Non-admin authenticated Google user denied", async () => {
  const db = otherUserContext().firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(db.collection("tenants").get());
  await assertFails(
    db.collection("expenses").doc("exp_1").set({
      title: "Hack",
      category: "Electricity Bill",
      amount: 1000,
      date: "2026-12-01",
      monthKey: "2026-12",
      propertyName: "RAM BHAVAN",
      paymentMethod: "CASH",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Admin can create, update, and reject occupied room deletion", async () => {
  const db = adminContext().firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    db.collection("rooms").doc("room_101").set({
      roomNumber: "101",
      floor: 1,
      monthlyRent: 7500,
      occupancyStatus: "VACANT",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject ghost field ("shadow update")
  await assertFails(
    db.collection("rooms").doc("room_102").set({
      roomNumber: "102",
      floor: 1,
      monthlyRent: 7500,
      occupancyStatus: "VACANT",
      extraGhost: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject @DocumentId "id" key inside payload
  await assertFails(
    db.collection("rooms").doc("room_103").set({
      id: "room_103",
      roomNumber: "103",
      floor: 1,
      monthlyRent: 7500,
      occupancyStatus: "VACANT",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Update to OCCUPIED
  await assertSucceeds(
    db.collection("rooms").doc("room_101").update({
      occupancyStatus: "OCCUPIED",
      currentTenantId: "tenant_1",
      currentTenantName: "Arjun Das",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Stranger cannot delete occupied room
  await assertFails(otherUserContext().firestore().collection("rooms").doc("room_101").delete());

  // Primary owner can delete occupied room during full dashboard reset
  await assertSucceeds(db.collection("rooms").doc("room_101").delete());
});

test("Admin tenant creation supports full 12-digit Aadhaar, rejects invalid IDs, and allows permanent delete", async () => {
  const db = adminContext().firestore();
  const ts = new Date(Date.now() - 2000);

  // Overlong invalid Aadhaar rejected (> 20 chars)
  await assertFails(
    db.collection("tenants").doc("t_bad").set({
      fullName: "Bad Entry",
      phoneNumber: "9876543210",
      idType: "Aadhaar",
      maskedAadhaar: "1234567890123456789012345",
      roomId: "room_101",
      roomNumber: "101",
      monthlyRent: 7500,
      securityDeposit: 15000,
      moveInDate: "2026-01-05",
      dueDay: 5,
      billingCycle: "ANNIVERSARY",
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid tenant with full 12-digit Aadhaar
  await assertSucceeds(
    db.collection("tenants").doc("t_001").set({
      fullName: "Sourav Ghosh",
      phoneNumber: "9876543210",
      idType: "Aadhaar",
      maskedAadhaar: "123456789012",
      roomId: "room_101",
      roomNumber: "101",
      monthlyRent: 7500,
      securityDeposit: 15000,
      moveInDate: "2026-01-05",
      dueDay: 5,
      billingCycle: "ANNIVERSARY",
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Archive succeeds
  await assertSucceeds(
    db.collection("tenants").doc("t_001").update({
      status: "ARCHIVED",
      moveOutDate: "2026-12-29",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Stranger cannot delete tenant
  await assertFails(otherUserContext().firestore().collection("tenants").doc("t_001").delete());

  // Authorized admin can permanently delete tenant
  await assertSucceeds(db.collection("tenants").doc("t_001").delete());
});

test("Payments are permanent and reject amount tampering or deletion", async () => {
  const db = adminContext().firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    db.collection("payments").doc("pay_001").set({
      obligationId: "t_001_2026-12",
      tenantId: "t_001",
      tenantName: "Sourav Ghosh",
      roomId: "room_101",
      roomNumber: "101",
      billingMonth: "2026-12",
      amountPaid: 4000,
      paymentDate: "2026-12-05",
      paymentMethod: "UPI",
      transactionRef: "UTR123456",
      receiptNumber: "RB-202612-0001",
      status: "RECORDED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Controlled correction note allowed
  await assertSucceeds(
    db.collection("payments").doc("pay_001").update({
      status: "CORRECTED",
      correctionNote: "Wrong UTR corrected",
      transactionRef: "UTR999888",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Amount tampering denied for everyone
  await assertFails(
    db.collection("payments").doc("pay_001").update({
      amountPaid: 100,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Stranger cannot delete payment
  await assertFails(otherUserContext().firestore().collection("payments").doc("pay_001").delete());

  // Primary owner can delete payment (demo cleanup / full dashboard reset)
  await assertSucceeds(db.collection("payments").doc("pay_001").delete());
});

test("Expenses, notifications, settings, and immutable audit_logs", async () => {
  const db = adminContext().firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    db.collection("expenses").doc("exp_001").set({
      title: "CESC Electricity Bill",
      category: "Electricity Bill",
      amount: 4250,
      date: "2026-12-10",
      monthKey: "2026-12",
      propertyName: "RAM BHAVAN",
      paymentMethod: "UPI",
      vendorName: "CESC",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject future timestamp
  await assertFails(
    db.collection("expenses").doc("exp_future").set({
      title: "Bad Timestamp",
      category: "Water Bill",
      amount: 500,
      date: "2026-12-10",
      monthKey: "2026-12",
      propertyName: "RAM BHAVAN",
      paymentMethod: "CASH",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(
    db.collection("notifications").doc("notif_001").set({
      title: "Payment Received",
      message: "₹4,000 received from Sourav Ghosh",
      type: "PAYMENT_RECEIVED",
      relatedId: "pay_001",
      read: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    db.collection("notifications").doc("notif_001").update({
      read: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    db.collection("settings").doc("main").set({
      defaultBillingCycle: "FIXED_DATE",
      defaultDueDay: 5,
      customCategories: ["Lift Maintenance"],
      reminderDaysBefore: 3,
      autoRemindersEnabled: true,
      paymentAlertsEnabled: true,
      overdueAlertsEnabled: true,
      expenseAlertsEnabled: true,
      currencySymbol: "₹",
      timezone: "Asia/Kolkata",
      propertyName: "RAM BHAVAN",
      propertyBengaliName: "রাম ভবন",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Primary owner can switch appMode between DEMO and CLIENT
  await assertSucceeds(
    db.collection("settings").doc("main").update({
      appMode: "CLIENT",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    db.collection("settings").doc("main").update({
      appMode: "DEMO",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Invalid appMode rejected
  await assertFails(
    db.collection("settings").doc("main").update({
      appMode: "INVALID_MODE",
      updatedAt: new Date(Date.now() - 250),
    })
  );

  await assertSucceeds(
    db.collection("audit_logs").doc("log_001").set({
      action: "PAYMENT_RECORDED",
      entityType: "payment",
      entityId: "pay_001",
      summary: "Recorded ₹4,000 UPI payment",
      actorEmail: ADMIN_EMAIL,
      createdAt: ts,
    })
  );

  // Audit log is append-only
  await assertFails(
    db.collection("audit_logs").doc("log_001").update({ summary: "Tampered" })
  );
  await assertFails(db.collection("audit_logs").doc("log_001").delete());
});

test("Co-Admin RBAC: owner manages allowlist, co-admin manages operations only, revocation is immediate", async () => {
  const CO_EMAIL = "caretaker@gmail.com";
  const CO_UID = "co_admin_001";
  const ownerDb = adminContext().firestore();
  const coDb = testEnv.authenticatedContext(CO_UID, {
    email: CO_EMAIL,
    email_verified: true,
  }).firestore();
  const unverifiedCoDb = testEnv.authenticatedContext(CO_UID, {
    email: CO_EMAIL,
    email_verified: false,
  }).firestore();
  const strangerDb = otherUserContext().firestore();
  const ts = new Date(Date.now() - 2000);

  // Stranger cannot list co_admins or read co-admin doc
  await assertFails(strangerDb.collection("co_admins").get());
  await assertFails(strangerDb.collection("co_admins").doc(CO_EMAIL).get());

  // Unlisted user can check own email doc (exists=false) but still denied on rooms
  await assertSucceeds(coDb.collection("co_admins").doc(CO_EMAIL).get());
  await assertFails(coDb.collection("rooms").get());

  // Owner cannot add invalid email doc id or primary owner email
  await assertFails(
    ownerDb.collection("co_admins").doc("not-an-email").set({
      email: "not-an-email",
      displayName: "Bad",
      addedByEmail: ADMIN_EMAIL,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner adds co-admin
  await assertSucceeds(
    ownerDb.collection("co_admins").doc(CO_EMAIL).set({
      email: CO_EMAIL,
      displayName: "Building Caretaker",
      addedByEmail: ADMIN_EMAIL,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Unverified co-admin email is still denied
  await assertFails(unverifiedCoDb.collection("rooms").get());

  // Active verified co-admin can create own admin profile and manage rooms
  await assertSucceeds(
    coDb.collection("admins").doc(CO_UID).set({
      uid: CO_UID,
      email: CO_EMAIL,
      displayName: "Building Caretaker",
      propertyName: "RAM BHAVAN",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    coDb.collection("rooms").doc("room_201").set({
      roomNumber: "201",
      floor: 2,
      monthlyRent: 8000,
      occupancyStatus: "VACANT",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Co-admin CANNOT list co_admins, add/delete co_admins, or edit settings
  await assertFails(coDb.collection("co_admins").get());
  await assertFails(
    coDb.collection("co_admins").doc("hacker@gmail.com").set({
      email: "hacker@gmail.com",
      displayName: "Hacker",
      addedByEmail: ADMIN_EMAIL,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(coDb.collection("co_admins").doc(CO_EMAIL).delete());
  await assertFails(
    coDb.collection("settings").doc("main").set({
      defaultBillingCycle: "FIXED_DATE",
      defaultDueDay: 5,
      currencySymbol: "₹",
      timezone: "Asia/Kolkata",
      propertyName: "RAM BHAVAN",
      propertyBengaliName: "রাম ভবন",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Co-admin CANNOT switch appMode in settings (primary owner only)
  await assertSucceeds(
    ownerDb.collection("settings").doc("main").set({
      defaultBillingCycle: "FIXED_DATE",
      defaultDueDay: 5,
      currencySymbol: "₹",
      timezone: "Asia/Kolkata",
      propertyName: "RAM BHAVAN",
      propertyBengaliName: "রাম ভবন",
      appMode: "CLIENT",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    coDb.collection("settings").doc("main").update({
      appMode: "DEMO",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Co-admin CANNOT delete payments, rooms, tenants, rent_obligations, expenses, or notifications
  await assertSucceeds(
    ownerDb.collection("payments").doc("pay_owner_only").set({
      obligationId: "t_001_2026-12",
      tenantId: "t_001",
      tenantName: "Sourav Ghosh",
      roomId: "room_201",
      roomNumber: "201",
      billingMonth: "2026-12",
      amountPaid: 5000,
      paymentDate: "2026-12-05",
      paymentMethod: "CASH",
      receiptNumber: "RB-202612-OWN1",
      status: "RECORDED",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    coDb.collection("tenants").doc("t_co_01").set({
      fullName: "Client Tenant",
      phoneNumber: "9876543210",
      idType: "Aadhaar",
      maskedAadhaar: "123456789012",
      roomId: "room_201",
      roomNumber: "201",
      monthlyRent: 8000,
      securityDeposit: 8000,
      moveInDate: "2026-12-01",
      dueDay: 1,
      billingCycle: "ANNIVERSARY",
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    coDb.collection("rent_obligations").doc("t_co_01_2027-01").set({
      tenantId: "t_co_01",
      tenantName: "Client Tenant",
      roomId: "room_201",
      roomNumber: "201",
      billingMonth: "2027-01",
      dueDate: "2027-01-01",
      amountDue: 8000,
      amountPaid: 0,
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    coDb.collection("expenses").doc("exp_co_01").set({
      title: "Client Expense",
      category: "Cleaning",
      amount: 500,
      date: "2026-12-10",
      monthKey: "2026-12",
      propertyName: "RAM BHAVAN",
      paymentMethod: "CASH",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    coDb.collection("notifications").doc("notif_co_01").set({
      title: "Alert",
      message: "Info",
      type: "SYSTEM",
      read: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(coDb.collection("payments").doc("pay_owner_only").delete());
  await assertFails(coDb.collection("rooms").doc("room_201").delete());
  await assertFails(coDb.collection("tenants").doc("t_co_01").delete());
  await assertFails(coDb.collection("rent_obligations").doc("t_co_01_2027-01").delete());
  await assertFails(coDb.collection("expenses").doc("exp_co_01").delete());
  await assertFails(coDb.collection("notifications").doc("notif_co_01").delete());

  // Primary owner removes co-admin -> immediate revocation
  await assertSucceeds(ownerDb.collection("co_admins").doc(CO_EMAIL).delete());
  await assertFails(coDb.collection("rooms").get());
});

