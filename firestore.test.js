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
    paymentRef: "CLK-UPI-88231",
    subtotalInr: 1299.0,
    deliveryFeeInr: 0.0,
    totalInr: 1299.0,
    status: "PLACED",
    trackingNote: "Order confirmed by Clokart",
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
  await assertFails(
    unauthDb.collection("products").doc("prod_unauth").set(sampleProductPayload("anon"))
  );
});

test("CEO Admin can create, update price, list all, and delete products; spoofed or customer writes fail", async () => {
  const ceoDb = ceoContext().firestore();
  const spoofDb = spoofedCeoContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();

  // Verified CEO creates product
  await assertSucceeds(
    ceoDb.collection("products").doc("prod_1").set(sampleProductPayload(CEO_UID))
  );

  // Spoofed CEO (email_verified: false) is rejected
  await assertFails(
    spoofDb.collection("products").doc("prod_spoof").set(sampleProductPayload("spoof_uid"))
  );

  // Customer cannot create or modify or delete products
  await assertFails(
    aliceDb.collection("products").doc("prod_cust").set(sampleProductPayload(ALICE_UID))
  );
  await assertFails(
    aliceDb.collection("products").doc("prod_1").update({
      priceInr: 1.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Verified CEO updates price, stock & product image
  await assertSucceeds(
    ceoDb.collection("products").doc("prod_1").update({
      priceInr: 1499.0,
      stockCount: 40,
      imageBase64: "SGVsbG9DbG9rYXJ0",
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

test("Customer profile & cart are strictly isolated per user", async () => {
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
});

test("Orders: Customer creates PLACED order & tracks; only CEO Admin advances Packing/Shipping/Delivery", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ceoDb = ceoContext().firestore();

  // Customer cannot create an order pre-marked DELIVERED
  await assertFails(
    aliceDb.collection("orders").doc("ord_bad").set(sampleOrderPayload(ALICE_UID, { status: "DELIVERED" }))
  );

  // Customer creates valid PLACED order
  await assertSucceeds(
    aliceDb.collection("orders").doc("ord_1").set(sampleOrderPayload(ALICE_UID))
  );

  // Customer cannot mark their own order SHIPPED or DELIVERED
  await assertFails(
    aliceDb.collection("orders").doc("ord_1").update({
      status: "DELIVERED",
      trackingNote: "Self-delivered",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot read Alice's orders
  await assertFails(bobDb.collection("orders").doc("ord_1").get());
  await assertFails(bobDb.collection("orders").where("userId", "==", ALICE_UID).get());

  // Alice can list her own orders
  await assertSucceeds(aliceDb.collection("orders").where("userId", "==", ALICE_UID).get());

  // CEO Admin can list all orders and advance Packing -> Shipped -> Delivered
  await assertSucceeds(ceoDb.collection("orders").get());
  await assertSucceeds(
    ceoDb.collection("orders").doc("ord_1").update({
      status: "PACKING",
      trackingNote: "Items packed at Clokart warehouse",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    ceoDb.collection("orders").doc("ord_1").update({
      status: "SHIPPED",
      trackingNote: "Dispatched via Clokart Express",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(
    ceoDb.collection("orders").doc("ord_1").update({
      status: "DELIVERED",
      trackingNote: "Delivered to customer",
      updatedAt: new Date(Date.now() - 200),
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
