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
    paymentStatus: "PAID",
    paymentRef: "TRV-UPI-88231",
    subtotalInr: 1299.0,
    deliveryFeeInr: 0.0,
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
  await assertFails(unauthDb.collection("store_settings").doc("upi_merchant").get());
  await assertFails(
    unauthDb.collection("products").doc("prod_unauth").set(sampleProductPayload("anon"))
  );
});

test("CEO Admin can create, update price, list all, and delete products; customer can only decrement stock on active products", async () => {
  const ceoDb = ceoContext().firestore();
  const spoofDb = spoofedCeoContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();

  // Verified CEO creates product
  await assertSucceeds(
    ceoDb.collection("products").doc("prod_1").set(sampleProductPayload(CEO_UID, { stockCount: 10 }))
  );

  // Spoofed CEO (email_verified: false) is rejected
  await assertFails(
    spoofDb.collection("products").doc("prod_spoof").set(sampleProductPayload("spoof_uid"))
  );

  // Customer cannot create or modify price or delete products
  await assertFails(
    aliceDb.collection("products").doc("prod_cust").set(sampleProductPayload(ALICE_UID))
  );
  await assertFails(
    aliceDb.collection("products").doc("prod_1").update({
      priceInr: 1.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Customer auto stock minus (decrementing stockCount from 10 to 8) succeeds
  await assertSucceeds(
    aliceDb.collection("products").doc("prod_1").update({
      stockCount: 8,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Customer cannot increment stock or set negative stock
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

  // Verified CEO updates price, stock & product image
  await assertSucceeds(
    ceoDb.collection("products").doc("prod_1").update({
      priceInr: 1499.0,
      stockCount: 40,
      imageBase64: "SGVsbG9Ucml2b2thcnQ=",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Oversized imageBase64 (> 250000 chars) is rejected
  await assertFails(
    ceoDb.collection("products").doc("prod_1").update({
      imageBase64: "A".repeat(260000),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Customer filtered active query succeeds; unfiltered query fails
  await assertSucceeds(aliceDb.collection("products").where("active", "==", true).get());
  await assertFails(aliceDb.collection("products").get());

  // CEO unfiltered list succeeds
  await assertSucceeds(ceoDb.collection("products").get());

  // CEO can delete product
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

  // Bob cannot read or write Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      fullName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice adds & updates cart item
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
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cart").get()
  );

  // Bob cannot read or write Alice's cart
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("cart").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("cart").doc("cart_1").delete()
  );

  // Alice can save and remove wishlist items; Bob cannot access Alice's wishlist
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wishlist").doc("prod_1").set({
      productId: "prod_1",
      createdAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("wishlist").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("wishlist").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("wishlist").doc("prod_1").delete()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wishlist").doc("prod_1").delete()
  );
});

test("Orders: UPI verification, Packing -> Delivery, and Return/Replacement lifecycle", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ceoDb = ceoContext().firestore();

  // Customer cannot create an order pre-marked DELIVERED
  await assertFails(
    aliceDb.collection("orders").doc("ord_bad").set(sampleOrderPayload(ALICE_UID, { status: "DELIVERED" }))
  );

  // Customer creates valid PLACED order with UPI_VERIFY_PENDING + coupon discount + UTR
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

  // Customer cannot submit forged excessive coupon discount (> 50% of subtotal)
  await assertFails(
    aliceDb.collection("orders").doc("ord_forged").set(
      sampleOrderPayload(ALICE_UID, { couponCode: "FAKE99", discountInr: 1200.0, totalInr: 99.0 })
    )
  );

  // Customer cannot mark their own order SHIPPED or DELIVERED, nor request return before delivery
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

  // Bob cannot read Alice's orders
  await assertFails(bobDb.collection("orders").doc("ord_1").get());
  await assertFails(bobDb.collection("orders").where("userId", "==", ALICE_UID).get());

  // Alice can list her own orders
  await assertSucceeds(aliceDb.collection("orders").where("userId", "==", ALICE_UID).get());

  // CEO Admin confirms UPI, packs, ships & delivers
  await assertSucceeds(ceoDb.collection("orders").get());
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

  // Once DELIVERED, Alice can submit Return / Replacement request; Bob cannot
  await assertFails(
    bobDb.collection("orders").doc("ord_1").update({
      status: "REPLACEMENT_REQUESTED",
      returnType: "REPLACEMENT",
      returnReason: "Hijack",
      trackingNote: "Hijack",
      updatedAt: new Date(Date.now() - 250),
    })
  );
  await assertSucceeds(
    aliceDb.collection("orders").doc("ord_1").update({
      status: "REPLACEMENT_REQUESTED",
      returnType: "REPLACEMENT",
      returnReason: "Size / Fit Issue - Need L instead of M",
      trackingNote: "Customer requested REPLACEMENT: Size / Fit Issue",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // CEO approves and completes replacement
  await assertSucceeds(
    ceoDb.collection("orders").doc("ord_1").update({
      status: "RETURN_APPROVED",
      trackingNote: "Pickup scheduled for tomorrow",
      updatedAt: new Date(Date.now() - 150),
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

  // Customer cannot create or list store_settings
  await assertFails(aliceDb.collection("store_settings").doc("upi_merchant").set(validUpi));
  await assertFails(aliceDb.collection("store_settings").get());

  // Invalid UPI format fails even for CEO
  await assertFails(
    ceoDb.collection("store_settings").doc("upi_merchant").set({
      ...validUpi,
      upiId: "not_a_upi_id",
    })
  );

  // CEO creates valid UPI merchant config; customer can read it at checkout
  await assertSucceeds(ceoDb.collection("store_settings").doc("upi_merchant").set(validUpi));
  await assertSucceeds(aliceDb.collection("store_settings").doc("upi_merchant").get());

  // Customer cannot modify merchant UPI ID
  await assertFails(
    aliceDb.collection("store_settings").doc("upi_merchant").update({
      upiId: "hacker@upi",
      updatedBy: ALICE_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Admin security config is restricted strictly to verified CEO Admin", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ceoDb = ceoContext().firestore();
  const now = new Date(Date.now() - 2000);

  const validConfig = {
    ceoEmail: CEO_EMAIL,
    saltHex: "a1b2c3d4e5f60718293a4b5c6d7e8f90",
    passwordHashHex: "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
    updatedBy: CEO_UID,
    createdAt: now,
    updatedAt: now,
  };

  await assertFails(aliceDb.collection("admin_config").doc("security").set(validConfig));
  await assertSucceeds(ceoDb.collection("admin_config").doc("security").set(validConfig));
  await assertFails(aliceDb.collection("admin_config").doc("security").get());
  await assertSucceeds(ceoDb.collection("admin_config").doc("security").get());
});
