const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_101";
const BOB_UID = "bob_other_202";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastTime = () => new Date(Date.now() - 5000);
const futureTime = () => new Date(Date.now() + 60000);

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

test("Unauthenticated user is denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("clients").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("parlour_appointments").get()
  );
});

test("Interior: client work type, extra work, status, vendor projects, payments & clean delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime();
  const userRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    userRef.collection("clients").doc("client_1").set({
      userId: ALICE_UID,
      businessId: "sahani_interiors",
      name: "Rajesh Verma",
      phone: "9876543210",
      workType: "False Ceiling",
      workDescription: "Living room POP & cove lighting",
      workDate: "2026-12-09",
      totalAmount: 180000,
      extraAmount: 0,
      extraItemsSummary: "",
      receivedAmount: 60000,
      status: "CONFIRMED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Add Extra Work + change status to HOLD
  await assertSucceeds(
    userRef.collection("clients").doc("client_1").update({
      extraAmount: 25000,
      extraItemsSummary: "PVC Wall Panel (+₹25,000)",
      status: "HOLD",
      updatedAt: pastTime(),
    })
  );

  // Invalid status rejected
  await assertFails(
    userRef.collection("clients").doc("client_1").update({
      status: "INVALID_STATUS",
      updatedAt: pastTime(),
    })
  );

  // Vendor & Vendor Project with workType & status
  await assertSucceeds(
    userRef.collection("vendors").doc("vendor_1").set({
      userId: ALICE_UID,
      businessId: "sahani_interiors",
      name: "Mahesh Carpenter",
      phone: "9845012345",
      specialty: "Carpentry",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    userRef.collection("vendor_projects").doc("vp_1").set({
      userId: ALICE_UID,
      businessId: "sahani_interiors",
      vendorId: "vendor_1",
      vendorName: "Mahesh Carpenter",
      vendorPhone: "9845012345",
      clientId: "client_1",
      clientName: "Rajesh Verma",
      workType: "Carpentry",
      workNote: "Wardrobe & TV unit",
      assignedDate: "2026-12-09",
      assignedValue: 75000,
      paidAmount: 25000,
      status: "CONFIRMED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cross-user access denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("vendor_projects").doc("vp_1").get()
  );

  // Owner clean delete succeeds
  await assertSucceeds(userRef.collection("vendor_projects").doc("vp_1").delete());
  await assertSucceeds(userRef.collection("clients").doc("client_1").delete());
});

test("Beauty Parlour: bookings, appointments (day/date/slot), students, staff payouts & status", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime();
  const userRef = aliceDb.collection("users").doc(ALICE_UID);

  // Parlour Booking with serviceType, extraAmount, status
  await assertSucceeds(
    userRef.collection("parlour_bookings").doc("book_1").set({
      userId: ALICE_UID,
      businessId: "priyanshi_parlour",
      clientName: "Ananya Sharma",
      phone: "9170434959",
      serviceType: "Bridal Makeup",
      service: "HD Bridal Makeup Package",
      bookingDate: "2026-12-18",
      totalAmount: 18000,
      extraAmount: 2500,
      extraItemsSummary: "Hair Extensions (+₹2,500)",
      paidAmount: 8000,
      status: "CONFIRMED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Parlour Appointment with day, date, timeSlot
  await assertSucceeds(
    userRef.collection("parlour_appointments").doc("appt_1").set({
      userId: ALICE_UID,
      businessId: "priyanshi_parlour",
      clientName: "Meera Singh",
      phone: "9812345678",
      serviceType: "Skin / Facial",
      service: "Gold Glow Facial & Cleanup",
      appointmentDate: "2026-12-14",
      appointmentDay: "Monday",
      timeSlot: "11:30 AM",
      totalAmount: 2200,
      extraAmount: 0,
      extraItemsSummary: "",
      paidAmount: 500,
      status: "CONFIRMED",
      notes: "Sensitive skin kit",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Appointment extra service + status update
  await assertSucceeds(
    userRef.collection("parlour_appointments").doc("appt_1").update({
      extraAmount: 800,
      extraItemsSummary: "Nail Art (+₹800)",
      status: "CANCELLED",
      updatedAt: pastTime(),
    })
  );

  // Parlour Student with courseType, extraAmount, status
  await assertSucceeds(
    userRef.collection("parlour_students").doc("stud_1").set({
      userId: ALICE_UID,
      businessId: "priyanshi_parlour",
      studentName: "Pooja Gupta",
      phone: "9123456789",
      courseType: "Makeup Training Course",
      course: "6-Month Pro Bridal & Makeup Diploma",
      enrollmentDate: "2026-12-01",
      totalFee: 25000,
      extraAmount: 3000,
      extraItemsSummary: "Practice Kit Fee (+₹3,000)",
      paidAmount: 10000,
      status: "CONFIRMED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Staff payout & appointment payment in unified ledger
  await assertSucceeds(
    userRef.collection("payments").doc("pay_staff_1").set({
      userId: ALICE_UID,
      businessId: "priyanshi_parlour",
      direction: "OUTGOING",
      partyType: "STAFF",
      partyId: "",
      partyName: "Riya Stylist",
      projectRef: "Monthly Staff Salary",
      paymentDate: "2026-12-09",
      amount: 12000,
      paymentMode: "UPI",
      notes: "December salary",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    userRef.collection("payments").doc("pay_appt_1").set({
      userId: ALICE_UID,
      businessId: "priyanshi_parlour",
      direction: "INCOMING",
      partyType: "APPOINTMENT",
      partyId: "appt_1",
      partyName: "Meera Singh",
      projectRef: "Gold Glow Facial & Cleanup",
      paymentDate: "2026-12-14",
      amount: 1700,
      paymentMode: "CASH",
      notes: "Balance settled",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Future timestamp rejected
  await assertFails(
    userRef.collection("parlour_appointments").doc("appt_1").update({
      updatedAt: futureTime(),
    })
  );

  // Cross-user list denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("parlour_appointments").get()
  );

  // Filtered business query succeeds
  await assertSucceeds(
    userRef
      .collection("parlour_appointments")
      .where("businessId", "==", "priyanshi_parlour")
      .get()
  );
});
