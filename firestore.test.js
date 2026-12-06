const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_123";
const ADMIN_EMAIL = "khasifkahn23@gmail.com";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("events").where("status", "==", "Published").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("bookings").where("userId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("favorites").where("userId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("notifications").where("userId", "==", ALICE_UID).get());
});

test("User profile isolation, self-role escalation prevention, and PII protection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const now = pastDate();

  // Alice can create her own user profile with role 'user'
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Johnson",
      email: "alice@example.com",
      phoneNumber: "555-0100",
      role: "user",
      accountStatus: "active",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice cannot self-promote to admin on create or update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      fullName: "Bob Escalator",
      email: "bob@example.com",
      role: "admin",
      accountStatus: "active",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read Alice's PII profile or list all users
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());

  // Spoofed unverified admin email is rejected
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(spoofDb.collection("users").get());
  await assertFails(spoofDb.collection("users").doc(ALICE_UID).get());

  // Verified bootstrapped admin can list users and update Alice's access
  const adminDb = adminContext().firestore();
  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      accountStatus: "suspended",
      updatedAt: pastDate(500),
    })
  );
});

test("Admin event lifecycle and user read/query alignment", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastDate(5000);

  const eventPayload = {
    eventName: "Kotlin Summit 2026",
    description: "Annual Android & Kotlin engineering conference.",
    imageUrl: "https://example.com/banner.jpg",
    category: "Conferences",
    eventDate: "2026-12-20",
    startTime: "09:00 AM",
    endTime: "05:00 PM",
    location: "San Francisco, CA",
    organizerName: "Tech Guild",
    organizerContact: "events@techguild.org",
    totalSeats: 200,
    availableSeats: 200,
    price: 49.0,
    registrationDeadline: "2026-12-18",
    status: "Published",
    featured: true,
    registrationCount: 0,
    createdBy: ADMIN_UID,
    createdAt: now,
    updatedAt: now,
  };

  // Non-admin cannot create or edit event metadata
  await assertFails(
    aliceDb.collection("events").doc("evt_1").set({
      ...eventPayload,
      createdBy: ALICE_UID,
    })
  );

  // Admin can create published event and draft event
  await assertSucceeds(adminDb.collection("events").doc("evt_1").set(eventPayload));
  await assertSucceeds(
    adminDb.collection("events").doc("evt_draft").set({
      ...eventPayload,
      eventName: "Secret Draft Event",
      status: "Draft",
    })
  );
  await assertSucceeds(
    adminDb.collection("events").doc("evt_done").set({
      ...eventPayload,
      eventName: "Completed Summit",
      status: "Completed",
    })
  );

  // User filtered query for Published events succeeds; unfiltered list or Draft get fails; Completed get by ID succeeds
  await assertSucceeds(aliceDb.collection("events").where("status", "==", "Published").get());
  await assertSucceeds(aliceDb.collection("events").doc("evt_done").get());
  await assertFails(aliceDb.collection("events").get());
  await assertFails(aliceDb.collection("events").doc("evt_draft").get());

  // Reject ghost fields and @DocumentId 'eventId' inside payload
  await assertFails(
    adminDb.collection("events").doc("evt_bad").set({
      ...eventPayload,
      eventId: "evt_bad",
    })
  );

  // Reject future timestamp
  await assertFails(
    adminDb.collection("events").doc("evt_future").set({
      ...eventPayload,
      createdAt: new Date(Date.now() + 60000),
    })
  );
});

test("Bookings creation, isolation, seat decrement, cancellation, and admin approval", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("events").doc("evt_1").set({
      eventName: "Workshop",
      description: "Hands-on Compose lab",
      category: "Workshops",
      eventDate: "2026-12-22",
      startTime: "10:00 AM",
      endTime: "01:00 PM",
      location: "Austin, TX",
      organizerName: "Compose Lab",
      organizerContact: "hello@composelab.dev",
      totalSeats: 50,
      availableSeats: 50,
      price: 0,
      registrationDeadline: "2026-12-21",
      status: "Published",
      featured: false,
      registrationCount: 0,
      createdBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    });
  });

  // Alice creates a valid booking for an existing event
  await assertSucceeds(
    aliceDb.collection("bookings").doc("bk_1").set({
      userId: ALICE_UID,
      userName: "Alice",
      userEmail: "alice@example.com",
      attendeePhone: "555-0100",
      notes: "Front row please",
      eventId: "evt_1",
      eventName: "Workshop",
      eventDate: "2026-12-22",
      eventLocation: "Austin, TX",
      attendeeCount: 2,
      bookingDate: now,
      updatedAt: now,
      bookingStatus: "Confirmed",
    })
  );

  // Alice updates event seats atomically (only availableSeats, registrationCount, updatedAt)
  await assertSucceeds(
    aliceDb.collection("events").doc("evt_1").update({
      availableSeats: 48,
      registrationCount: 2,
      updatedAt: pastDate(1000),
    })
  );

  // Alice cannot alter eventName or price
  await assertFails(
    aliceDb.collection("events").doc("evt_1").update({
      eventName: "Hacked",
      updatedAt: pastDate(500),
    })
  );

  // Orphaned booking for non-existent event fails
  await assertFails(
    aliceDb.collection("bookings").doc("bk_orphan").set({
      userId: ALICE_UID,
      userName: "Alice",
      userEmail: "alice@example.com",
      eventId: "nonexistent_evt",
      eventName: "Ghost",
      eventDate: "2026-12-22",
      eventLocation: "Nowhere",
      attendeeCount: 1,
      bookingDate: now,
      updatedAt: now,
      bookingStatus: "Confirmed",
    })
  );

  // Bob cannot read, list unfiltered, or cancel Alice's booking
  await assertFails(bobDb.collection("bookings").doc("bk_1").get());
  await assertFails(bobDb.collection("bookings").get());
  await assertFails(
    bobDb.collection("bookings").doc("bk_1").update({
      bookingStatus: "Cancelled",
      updatedAt: pastDate(500),
    })
  );

  // Alice filtered query succeeds
  await assertSucceeds(aliceDb.collection("bookings").where("userId", "==", ALICE_UID).get());

  // Alice cancels her booking; once Cancelled, terminal state lock blocks further non-admin edits
  await assertSucceeds(
    aliceDb.collection("bookings").doc("bk_1").update({
      bookingStatus: "Cancelled",
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    aliceDb.collection("bookings").doc("bk_1").update({
      bookingStatus: "Confirmed",
      updatedAt: pastDate(200),
    })
  );

  // Admin can list all bookings and update status
  await assertSucceeds(adminDb.collection("bookings").get());
  await assertSucceeds(
    adminDb.collection("bookings").doc("bk_1").update({
      bookingStatus: "Confirmed",
      updatedAt: pastDate(100),
    })
  );
});

test("Favorites and Notifications isolation and validation", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(3000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("events").doc("evt_1").set({
      eventName: "Concert",
      description: "Live jazz evening",
      category: "Concerts",
      eventDate: "2026-12-25",
      startTime: "07:00 PM",
      endTime: "10:00 PM",
      location: "Chicago, IL",
      organizerName: "Jazz Club",
      organizerContact: "info@jazz.org",
      totalSeats: 100,
      availableSeats: 100,
      price: 25.0,
      registrationDeadline: "2026-12-24",
      status: "Published",
      featured: false,
      registrationCount: 0,
      createdBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    });
  });

  // Favorites
  await assertSucceeds(
    aliceDb.collection("favorites").doc(`${ALICE_UID}_evt_1`).set({
      userId: ALICE_UID,
      eventId: "evt_1",
      createdAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("favorites").where("userId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("favorites").doc(`${ALICE_UID}_evt_1`).delete());
  await assertSucceeds(aliceDb.collection("favorites").doc(`${ALICE_UID}_evt_1`).delete());

  // Notifications
  await assertSucceeds(
    adminDb.collection("notifications").doc("notif_1").set({
      userId: ALICE_UID,
      title: "Event Reminder",
      message: "Concert starts tomorrow!",
      eventId: "evt_1",
      type: "Reminder",
      read: false,
      createdAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("notifications").where("userId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("notifications").doc("notif_1").get());
  await assertSucceeds(
    aliceDb.collection("notifications").doc("notif_1").update({ read: true })
  );
  await assertFails(
    aliceDb.collection("notifications").doc("notif_1").update({ title: "Tampered" })
  );
});
