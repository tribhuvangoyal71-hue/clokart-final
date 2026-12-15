const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_customer_1";
const BOB_UID = "bob_customer_2";
const CEO_UID = "ceo_tribhuvan_1";
const CEO_EMAIL = "tribhuvangoyal71@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function ceoContext() {
  return testEnv.authenticatedContext(CEO_UID, {
    email: CEO_EMAIL,
    email_verified: true,
  });
}

function spoofedCeoContext() {
  return testEnv.authenticatedContext("spoof_uid", {
    email: CEO_EMAIL,
    email_verified: false,
  });
}

function sampleProductPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    name: "Royal Oxford Shirt",
    description: "Tailored 100% cotton shirt",
    categoryId: "clothes",
    subCategory: "Shirts",
    priceInr: 1299.0,
    originalPriceInr: 1999.0,
    sizes: ["S", "M", "L", "XL"],
    colors: ["Navy", "White", "Sky Blue"],
    designs: ["Slim Fit", "Regular Fit"],
    stockCount: 25,
    active: true,
    featured: true,
    imageKey: "clothes",
    createdBy: uid,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function sampleOrderPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    customerName: "Alice Sharma",
    customerPhone: "+919876543210",
    shippingAddress: "42 MG Road, Bengaluru, Karnataka - 560001",
    paymentMethod: "ONLINE",
    paymentStatus: "UPI_VERIFY_PENDING",
    paymentRef: "UTR-432198765432",
    upiTxnRef: "432198765432",
    subtotalInr: 1299.0,
    deliveryFeeInr: 0.0,
    discountInr: 0.0,
    couponCode: "",
    totalInr: 1299.0,
    status: "PLACED",
    trackingNote: "Order confirmed by Trivokart",
    items: [
      {
        productId: "prod_1",
        productName: "Royal Oxford Shirt",
        priceInr: 1299.0,
        quantity: 1,
        selectedSize: "M",
        selectedColor: "Navy",
        selectedDesign: "Slim Fit",
      },
    ],
    createdAt: now,
    updatedAt: now,
    ...overrides,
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
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("products").where("active", "==", true).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("orders").where("userId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("admin_config").doc("security").get());
  await assertFails(unauthDb.collection("admin_logs").get());
  await assertFails(unauthDb.collection("store_settings").doc("upi_merchant").get());
  await assertFails(
    unauthDb.collection("products").doc("prod_unauth").set(sampleProductPayload("anon"))
  );
});

test("CEO Admin manages products; customer can only decrement stock on active products", async () => {
  const ceoDb = ceoContext().firestore();
  const spoofDb = spoofedCeoContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();

  await assertSucceeds(
    ceoDb.collection("products").doc("prod_1").set(sampleProductPayload(CEO_UID, { stockCount: 10 }))
  );

  await assertFails(
    spoofDb.collection("products").doc("prod_spoof").set(sampleProductPayload("spoof_uid"))
  );

  await assertFails(
    aliceDb.collection("products").doc("prod_cust").set(sampleProductPayload(ALICE_UID))
  );
  await assertFails(
    aliceDb.collection("products").doc("prod_1").update({
      priceInr: 1.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("products").doc("prod_1").update({
      stockCount: 8,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceDb.collection("products").doc("prod_1").update({
      stockCount: 12,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    aliceDb.collection("products").doc("prod_1").update({
      stockCount: -1,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  await assertSucceeds(
    ceoDb.collection("products").doc("prod_1").update({
      priceInr: 1499.0,
      stockCount: 40,
      imageBase64: "SGVsbG9Ucml2b2thcnQ=",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    ceoDb.collection("products").doc("prod_1").update({
      imageBase64: "A".repeat(260000),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(aliceDb.collection("products").where("active", "==", true).get());
  await assertFails(aliceDb.collection("products").get());
  await assertSucceeds(ceoDb.collection("products").get());
  await assertSucceeds(ceoDb.collection("products").doc("prod_1").delete());
});

test("Customer profile, cart & wishlist are strictly isolated per user", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Sharma",
      email: "alice@gmail.com",
      phone: "+919876543210",
      addressLine: "42 MG Road",
      city: "Bengaluru",
      state: "Karnataka",
      pincode: "560001",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      fullName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cart").doc("cart_1").set({
      productId: "prod_1",
      productName: "Royal Oxford Shirt",
      categoryId: "clothes",
      priceInr: 1299.0,
      quantity: 2,
      selectedSize: "M",
      selectedColor: "Navy",
      selectedDesign: "Slim Fit",
      imageKey: "clothes",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cart").doc("cart_1").update({
      quantity: 3,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("cart").get());

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("cart").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("cart").doc("cart_1").delete()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wishlist").doc("prod_1").set({
      productId: "prod_1",
      createdAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("wishlist").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("wishlist").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wishlist").doc("prod_1").delete()
  );
});

test("Orders enforce server-side product prices, coupons, totals, and UPI_VERIFY_PENDING gate", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ceoDb = ceoContext().firestore();

  // Seed authoritative product price = 1299.0
  await assertSucceeds(
    ceoDb.collection("products").doc("prod_1").set(sampleProductPayload(CEO_UID, { priceInr: 1299.0, stockCount: 15 }))
  );

  // Customer CANNOT pre-mark an online UPI order as PAID (must go through UPI_VERIFY_PENDING)
  await assertFails(
    aliceDb.collection("orders").doc("ord_spoof_paid").set(
      sampleOrderPayload(ALICE_UID, { paymentStatus: "PAID" })
    )
  );

  // Customer CANNOT tamper with product unit price (e.g. changing 1299 -> 1.0)
  await assertFails(
    aliceDb.collection("orders").doc("ord_tampered_price").set(
      sampleOrderPayload(ALICE_UID, {
        subtotalInr: 1.0,
        deliveryFeeInr: 49.0,
        totalInr: 50.0,
        items: [
          {
            productId: "prod_1",
            productName: "Royal Oxford Shirt",
            priceInr: 1.0,
            quantity: 1,
            selectedSize: "M",
            selectedColor: "Navy",
            selectedDesign: "Slim Fit",
          },
        ],
      })
    )
  );

  // Customer CANNOT submit forged coupon discount (> 10% for TRIVO10)
  await assertFails(
    aliceDb.collection("orders").doc("ord_forged_coupon").set(
      sampleOrderPayload(ALICE_UID, { couponCode: "TRIVO10", discountInr: 900.0, totalInr: 399.0 })
    )
  );

  // Valid customer order with real server-matched price, TRIVO10 discount, and UPI_VERIFY_PENDING succeeds
  await assertSucceeds(
    aliceDb.collection("orders").doc("ord_1").set(
      sampleOrderPayload(ALICE_UID, {
        paymentStatus: "UPI_VERIFY_PENDING",
        upiTxnRef: "432198765432",
        couponCode: "TRIVO10",
        discountInr: 130.0,
        totalInr: 1169.0,
      })
    )
  );

  // Customer cannot self-approve order delivery or request return before delivery
  await assertFails(
    aliceDb.collection("orders").doc("ord_1").update({
      status: "DELIVERED",
      trackingNote: "Self-delivered",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("orders").doc("ord_1").update({
      status: "RETURN_REQUESTED",
      returnType: "RETURN",
      returnReason: "Too early",
      trackingNote: "Requested early",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(bobDb.collection("orders").doc("ord_1").get());
  await assertSucceeds(aliceDb.collection("orders").where("userId", "==", ALICE_UID).get());

  // CEO verifies UPI payment -> PAID and delivers order
  await assertSucceeds(
    ceoDb.collection("orders").doc("ord_1").update({
      status: "PACKING",
      paymentStatus: "PAID",
      trackingNote: "UPI verified & packed at Trivokart",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    ceoDb.collection("orders").doc("ord_1").update({
      status: "DELIVERED",
      trackingNote: "Delivered to customer",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Once DELIVERED, Alice submits Return / Replacement request
  await assertSucceeds(
    aliceDb.collection("orders").doc("ord_1").update({
      status: "REPLACEMENT_REQUESTED",
      returnType: "REPLACEMENT",
      returnReason: "Size / Fit Issue - Need L instead of M",
      trackingNote: "Customer requested REPLACEMENT",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertSucceeds(
    ceoDb.collection("orders").doc("ord_1").update({
      status: "RETURN_COMPLETED",
      trackingNote: "Replacement delivered & stock settled",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Merchant UPI store_settings readable by shoppers, writable ONLY by verified CEO Admin", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ceoDb = ceoContext().firestore();
  const now = new Date(Date.now() - 2000);

  const validUpi = {
    upiId: "tribhuvan.trivokart@okicici",
    payeeName: "Tribhuvan Goyal - Trivokart",
    merchantNote: "Pay securely via UPI",
    updatedBy: CEO_UID,
    createdAt: now,
    updatedAt: now,
  };

  await assertFails(aliceDb.collection("store_settings").doc("upi_merchant").set(validUpi));
  await assertFails(aliceDb.collection("store_settings").get());
  await assertSucceeds(ceoDb.collection("store_settings").doc("upi_merchant").set(validUpi));
  await assertSucceeds(aliceDb.collection("store_settings").doc("upi_merchant").get());
});

test("Admin security config (with 2FA/lockout) & immutable admin_logs strictly restricted to verified CEO Admin", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const spoofDb = spoofedCeoContext().firestore();
  const ceoDb = ceoContext().firestore();
  const now = new Date(Date.now() - 2000);

  const validConfig = {
    ceoEmail: CEO_EMAIL,
    saltHex: "a1b2c3d4e5f60718293a4b5c6d7e8f90",
    passwordHashHex: "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
    hashAlgorithm: "PBKDF2_SHA256",
    twoFactorEnabled: true,
    totpSecretBase32: "JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP",
    biometricQuickEnabled: true,
    failedAttempts: 0,
    lockedUntilEpochMs: 0,
    updatedBy: CEO_UID,
    createdAt: now,
    updatedAt: now,
  };

  await assertFails(aliceDb.collection("admin_config").doc("security").set(validConfig));
  await assertFails(spoofDb.collection("admin_config").doc("security").set(validConfig));
  await assertSucceeds(ceoDb.collection("admin_config").doc("security").set(validConfig));
  await assertFails(aliceDb.collection("admin_config").doc("security").get());
  await assertSucceeds(ceoDb.collection("admin_config").doc("security").get());

  // Append-only Admin Activity Logs: CEO can create & read, NEVER update or delete; non-admin denied
  const logEntry = {
    actorUid: CEO_UID,
    actorEmail: CEO_EMAIL,
    actionType: "VAULT_UNLOCK",
    targetId: "security",
    summary: "CEO Tribhuvan Goyal unlocked Vault with 2FA",
    createdAt: now,
  };
  await assertFails(aliceDb.collection("admin_logs").doc("log_1").set(logEntry));
  await assertFails(aliceDb.collection("admin_logs").get());
  await assertSucceeds(ceoDb.collection("admin_logs").doc("log_1").set(logEntry));
  await assertSucceeds(ceoDb.collection("admin_logs").get());
  await assertFails(
    ceoDb.collection("admin_logs").doc("log_1").update({ summary: "Erased" })
  );
  await assertFails(ceoDb.collection("admin_logs").doc("log_1").delete());
});
