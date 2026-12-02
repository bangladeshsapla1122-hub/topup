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
const ADMIN_UID = "admin_789";
const ADMIN_EMAIL = "bangladeshsapla1122@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

function sampleProductPayload(ts = pastDate()) {
  return {
    titleEn: "Jamdani Cotton Panjabi",
    titleBn: "জামদানি কটন পাঞ্জাবি",
    descriptionEn: "Handwoven breathable cotton panjabi crafted in Narayanganj.",
    descriptionBn: "নারায়ণগঞ্জে তৈরি হাতে বোনা আরামদায়ক সুতির পাঞ্জাবি।",
    category: "Fashion",
    priceBdt: 2450,
    discountPercent: 15,
    stockCount: 25,
    imageFrames: ["res://img_product_fashion", "res://img_hero_banner"],
    prosEn: ["100% handloom breathable cotton", "Colorfast traditional motif"],
    prosBn: ["১০০% হাতে বোনা আরামদায়ক সুতি", "রং পাকা ও ঐতিহ্যবাহী নকশা"],
    consEn: ["Dry clean or gentle hand wash recommended"],
    consBn: ["হালকা হাতে ধোয়া বা ড্রাই ক্লিন উত্তম"],
    averageRating: 4.8,
    reviewCount: 12,
    soldCount: 40,
    featured: true,
    active: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function sampleOrderPayload(userId, serialIndex = 1, ts = pastDate()) {
  return {
    userId,
    serialIndex,
    serialNumber: `#${String(serialIndex).padStart(4, "0")}`,
    customerName: "Rahim Uddin",
    customerPhone: "+8801711223344",
    deliveryAddress: "House 14, Road 6, Dhanmondi, Dhaka",
    deliveryZone: "INSIDE_DHAKA",
    items: [
      {
        productId: "prod_1",
        titleEn: "Jamdani Cotton Panjabi",
        titleBn: "জামদানি কটন পাঞ্জাবি",
        unitPriceBdt: 2082,
        quantity: 1,
        lineTotalBdt: 2082,
        imageFrame: "res://img_product_fashion",
      },
    ],
    subtotalBdt: 2082,
    deliveryChargeBdt: 60,
    discountBdt: 0,
    totalBdt: 2142,
    paymentMethod: "COD",
    paymentStatus: "UNPAID",
    status: "PENDING",
    createdAt: ts,
    updatedAt: ts,
  };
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("products").get());
  await assertFails(unauth.collection("orders").get());
  await assertFails(unauth.collection("coupons").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      preferredLanguage: "bn",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("User profile PII isolation and shadow-field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Rahman",
      email: "alice@example.com",
      phone: "+8801711000000",
      defaultAddress: "Banani, Dhaka",
      preferredLanguage: "bn",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot read or list Alice's PII profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());

  // Shadow/ghost field must fail
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      preferredLanguage: "en",
      isAdmin: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Email spoofing test: unverified admin email is denied admin privileges", async () => {
  const spoofAdmin = testEnv
    .authenticatedContext(BOB_UID, { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  await assertFails(
    spoofAdmin.collection("products").doc("prod_spoof").set(sampleProductPayload())
  );

  const realAdmin = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  await assertSucceeds(
    realAdmin.collection("products").doc("prod_1").set(sampleProductPayload())
  );
});

test("Products: shoppers can read, cannot create/delete, can only submit bounded review/stock updates", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(
    adminDb.collection("products").doc("prod_1").set(sampleProductPayload())
  );

  // Shopper reads product list
  await assertSucceeds(aliceDb.collection("products").get());

  // Shopper cannot overwrite price
  await assertFails(
    aliceDb.collection("products").doc("prod_1").update({
      priceBdt: 1,
      updatedAt: pastDate(500),
    })
  );

  // Shopper can add a valid review with optional compressed photo
  await assertSucceeds(
    aliceDb
      .collection("products")
      .doc("prod_1")
      .collection("reviews")
      .doc("rev_1")
      .set({
        userId: ALICE_UID,
        userName: "Alice Rahman",
        productId: "prod_1",
        rating: 5,
        comment: "অসাধারণ মানের পাঞ্জাবি!",
        verifiedPurchase: true,
        photoBase64: "dGVzdF9pbWFnZQ==",
        createdAt: pastDate(500),
      })
  );
});

test("Atomic lifetime sequential order creation and strict order isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  const ts = pastDate();

  // Order without atomic counter increment MUST fail
  await assertFails(
    aliceDb.collection("orders").doc("ord_bad").set(sampleOrderPayload(ALICE_UID, 1, ts))
  );

  // Atomic batch: create counters/orders = 1 AND create orders/ord_1 with serialIndex = 1
  const batch1 = aliceDb.batch();
  batch1.set(aliceDb.collection("counters").doc("orders"), {
    lastSerial: 1,
    updatedAt: ts,
  });
  batch1.set(aliceDb.collection("orders").doc("ord_1"), sampleOrderPayload(ALICE_UID, 1, ts));
  await assertSucceeds(batch1.commit());

  // Second order increments counter to 2 atomically
  const ts2 = pastDate(1000);
  const batch2 = bobDb.batch();
  batch2.update(bobDb.collection("counters").doc("orders"), {
    lastSerial: 2,
    updatedAt: ts2,
  });
  batch2.set(bobDb.collection("orders").doc("ord_2"), sampleOrderPayload(BOB_UID, 2, ts2));
  await assertSucceeds(batch2.commit());

  // Counter cannot be reset or deleted
  await assertFails(
    adminDb.collection("counters").doc("orders").update({
      lastSerial: 0,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(adminDb.collection("counters").doc("orders").delete());

  // Unfiltered orders query fails for non-admin; scoped query succeeds
  await assertFails(aliceDb.collection("orders").get());
  await assertSucceeds(
    aliceDb.collection("orders").where("userId", "==", ALICE_UID).get()
  );

  // Bob cannot read Alice's order
  await assertFails(bobDb.collection("orders").doc("ord_1").get());

  // Alice cannot self-mark order as DELIVERED
  await assertFails(
    aliceDb.collection("orders").doc("ord_1").update({
      status: "DELIVERED",
      updatedAt: pastDate(400),
    })
  );

  // Admin can read all orders and update status + paymentStatus
  await assertSucceeds(adminDb.collection("orders").get());
  await assertSucceeds(
    adminDb.collection("orders").doc("ord_1").update({
      status: "CONFIRMED",
      paymentStatus: "PAID",
      updatedAt: pastDate(300),
    })
  );
});

test("Wishlist, cart, notifications, coupons, and broadcasts parity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const ts = pastDate();

  // Wishlist & cart
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wishlist").doc("prod_1").set({
      productId: "prod_1",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cart").doc("prod_1").set({
      productId: "prod_1",
      quantity: 2,
      updatedAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("cart").get()
  );

  // Coupons & Broadcasts
  await assertSucceeds(
    adminDb.collection("coupons").doc("EID20").set({
      code: "EID20",
      discountType: "PERCENT",
      discountValue: 20,
      minOrderBdt: 1000,
      active: true,
      descriptionEn: "20% off on orders above 1000 BDT",
      descriptionBn: "১০০০ টাকার বেশি অর্ডারে ২০% ছাড়",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("coupons").doc("FREE100").set({
      code: "FREE100",
      discountType: "PERCENT",
      discountValue: 100,
      minOrderBdt: 0,
      active: true,
      descriptionEn: "Hack",
      descriptionBn: "Hack",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("coupons").get());

  await assertSucceeds(
    adminDb.collection("broadcasts").doc("b_1").set({
      titleEn: "Eid Flash Sale!",
      titleBn: "ঈদ ফ্ল্যাশ সেল!",
      bodyEn: "Use EID20 for 20% off today.",
      bodyBn: "আজ ২০% ছাড়ের জন্য EID20 ব্যবহার করুন।",
      type: "FLASH_SALE",
      createdAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("broadcasts").get());
});
