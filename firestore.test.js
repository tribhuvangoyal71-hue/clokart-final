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

  // CEO verifies UPI payment -> PAID, dispatches courier with AWB, and delivers order
  await assertSucceeds(
    ceoDb.collection("orders").doc("ord_1").update({
      status: "PACKING",
      paymentStatus: "PAID",
      trackingNote: "UPI verified & packed at Trivokart",
      updatedAt: new Date(Date.now() - 450),
    })
  );

  // Customer cannot spoof or tamper with courier partner / AWB tracking
  await assertFails(
    aliceDb.collection("orders").doc("ord_1").update({
      courierPartner: "FakeCourier",
      awbNumber: "FAKE12345",
      updatedAt: new Date(Date.now() - 420),
    })
  );

  // Insecure non-HTTPS trackingUrl is rejected even for admin
  await assertFails(
    ceoDb.collection("orders").doc("ord_1").update({
      status: "SHIPPED",
      courierPartner: "Delhivery",
      awbNumber: "DLV987654321",
      trackingUrl: "http://insecure.example.com/track",
      updatedAt: new Date(Date.now() - 410),
    })
  );

  // Valid HTTPS courier dispatch succeeds for CEO
  await assertSucceeds(
    ceoDb.collection("orders").doc("ord_1").update({
      status: "SHIPPED",
      courierPartner: "Delhivery",
      awbNumber: "DLV987654321",
      trackingUrl: "https://www.delhivery.com/track/package/DLV987654321",
      estimatedDelivery: "2-3 Days",
      trackingNote: "Shipped via Delhivery • AWB DLV987654321 • ETA: 2-3 Days",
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

test("Own-fleet Trivokart Delivery riders: CEO-managed fleet, isolated assigned orders, and OTP-gated delivery", async () => {
  const ceoDb = ceoContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  const riderEmail = "raju.rider@gmail.com";
  const riderDb = testEnv.authenticatedContext("raju_uid", { email: "Raju.Rider@gmail.com", email_verified: true }).firestore();
  const otherRiderDb = testEnv.authenticatedContext("other_rider_uid", { email: "other.rider@gmail.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  // Seed product & COD order from Alice
  await assertSucceeds(
    ceoDb.collection("products").doc("prod_fleet").set(sampleProductPayload(CEO_UID, { priceInr: 799.0, stockCount: 10 }))
  );
  await assertSucceeds(
    aliceDb.collection("orders").doc("ord_fleet_1").set({
      userId: ALICE_UID,
      customerName: "Alice Sharma",
      customerPhone: "+919876543210",
      shippingAddress: "42 MG Road, Bengaluru - 560001",
      paymentMethod: "COD",
      paymentStatus: "PENDING_COD",
      paymentRef: "COD-PAY-ON-DELIVERY",
      subtotalInr: 799.0,
      deliveryFeeInr: 49.0,
      discountInr: 0.0,
      couponCode: "",
      totalInr: 848.0,
      status: "PLACED",
      trackingNote: "Order placed",
      items: [
        {
          productId: "prod_fleet",
          productName: "Royal Oxford Shirt",
          priceInr: 799.0,
          quantity: 1,
          selectedSize: "M",
          selectedColor: "Navy",
          selectedDesign: "Slim Fit",
        },
      ],
      createdAt: now,
      updatedAt: now,
    })
  );
  // Remove upiTxnRef undefined cleanly? Wait - let's use clean payload
  await assertSucceeds(
    aliceDb.collection("orders").doc("ord_unassigned").set({
      userId: ALICE_UID,
      customerName: "Alice Sharma",
      customerPhone: "+919876543210",
      shippingAddress: "42 MG Road, Bengaluru - 560001",
      paymentMethod: "COD",
      paymentStatus: "PENDING_COD",
      paymentRef: "COD-PAY-ON-DELIVERY",
      subtotalInr: 799.0,
      deliveryFeeInr: 49.0,
      discountInr: 0.0,
      couponCode: "",
      totalInr: 848.0,
      status: "PLACED",
      trackingNote: "Order placed",
      items: [
        {
          productId: "prod_fleet",
          productName: "Royal Oxford Shirt",
          priceInr: 799.0,
          quantity: 1,
          selectedSize: "M",
          selectedColor: "Navy",
          selectedDesign: "Slim Fit",
        },
      ],
      createdAt: now,
      updatedAt: now,
    })
  );

const SAMPLE_FACE_BASE64 = "TRIVOKART_RIDER_FACE_JPEG_BASE64_VERIFIED_PHOTO_0123456789ABCDEF";

  // Non-admin cannot register a rider
  const riderPayload = {
    email: riderEmail,
    name: "Raju Kumar",
    phone: "+919811122233",
    vehicle: "Bike • Zone A",
    facePhotoBase64: SAMPLE_FACE_BASE64,
    emergencyPhone: "+919811199999",
    idProofLast4: "4821",
    codLimitInr: 3000.0,
    active: true,
    addedBy: CEO_UID,
    createdAt: now,
    updatedAt: now,
  };
  await assertFails(riderDb.collection("delivery_partners").doc(riderEmail).set({ ...riderPayload, addedBy: "raju_uid" }));
  await assertSucceeds(ceoDb.collection("delivery_partners").doc(riderEmail).set(riderPayload));

  // Rider can read own profile, cannot list all riders
  await assertSucceeds(riderDb.collection("delivery_partners").doc(riderEmail).get());
  await assertFails(riderDb.collection("delivery_partners").get());

  // CEO assigns ord_fleet_1 to Raju + stores OTP hash on order & plaintext OTP in Alice's private subcollection
  const otpHash = "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08";
  await assertSucceeds(
    ceoDb.collection("orders").doc("ord_fleet_1").update({
      status: "PACKING",
      courierPartner: "Trivokart Delivery",
      assignedRiderEmail: riderEmail,
      assignedRiderName: "Raju Kumar",
      assignedRiderPhone: "+919811122233",
      assignedRiderFaceBase64: SAMPLE_FACE_BASE64,
      estimatedDelivery: "Today, 4-6 PM",
      deliveryOtpHash: otpHash,
      trackingNote: "Assigned to Trivokart Rider Raju Kumar",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    ceoDb.collection("users").doc(ALICE_UID).collection("delivery_otps").doc("ord_fleet_1").set({
      orderId: "ord_fleet_1",
      otp: "4829",
      riderName: "Raju Kumar",
      createdAt: now,
    })
  );

  // Alice CAN read her private OTP; Rider CANNOT read Alice's private OTP!
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("delivery_otps").doc("ord_fleet_1").get());
  await assertFails(riderDb.collection("users").doc(ALICE_UID).collection("delivery_otps").doc("ord_fleet_1").get());

  // Raju can list/read ONLY orders assigned to raju.rider@gmail.com, NOT unassigned orders or other riders' queries
  await assertSucceeds(riderDb.collection("orders").where("assignedRiderEmail", "==", riderEmail).get());
  await assertFails(riderDb.collection("orders").doc("ord_unassigned").get());
  await assertFails(otherRiderDb.collection("orders").doc("ord_fleet_1").get());

  // Raju picks up parcel: PACKING -> SHIPPED
  await assertSucceeds(
    riderDb.collection("orders").doc("ord_fleet_1").update({
      status: "SHIPPED",
      trackingNote: "Out for delivery with Trivokart Rider Raju Kumar",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Raju CANNOT mark DELIVERED with wrong OTP hash
  await assertFails(
    riderDb.collection("orders").doc("ord_fleet_1").update({
      status: "DELIVERED",
      paymentStatus: "PAID",
      deliveryOtpEnteredHash: "wronghash000",
      trackingNote: "Delivered",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Raju CANNOT mark DELIVERED AND self-certify codSettledToCompany = true!
  await assertFails(
    riderDb.collection("orders").doc("ord_fleet_1").update({
      status: "DELIVERED",
      paymentStatus: "PAID",
      deliveryOtpEnteredHash: otpHash,
      codSettledToCompany: true,
      trackingNote: "Delivered",
      updatedAt: new Date(Date.now() - 250),
    })
  );

  // Raju CAN mark DELIVERED + collect COD PAID once customer's 4-digit OTP hash matches
  await assertSucceeds(
    riderDb.collection("orders").doc("ord_fleet_1").update({
      status: "DELIVERED",
      paymentStatus: "PAID",
      deliveryOtpEnteredHash: otpHash,
      trackingNote: "Delivered by Trivokart Rider Raju Kumar (OTP Verified)",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Open Zomato/Swiggy-style rider onboarding: applicant requests permission, CEO issues 6-digit OTP, rider self-activates atomically", async () => {
  const ceoDb = ceoContext().firestore();
  const applicantEmail = "suresh.driver@gmail.com";
  const applicantUid = "suresh_uid";
  const applicantDb = testEnv.authenticatedContext(applicantUid, {
    email: "Suresh.Driver@gmail.com",
    email_verified: true,
  }).firestore();
  const nosyDb = testEnv.authenticatedContext("nosy_uid", {
    email: "nosy@gmail.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  const facePhoto = "TRIVOKART_RIDER_FACE_JPEG_BASE64_VERIFIED_PHOTO_0123456789ABCDEF";

  // Applicant CANNOT apply without mandatory Face Photo
  await assertFails(
    applicantDb.collection("delivery_requests").doc(applicantEmail).set({
      uid: applicantUid,
      email: applicantEmail,
      name: "Suresh Yadav",
      phone: "+919900112233",
      vehicle: "Scooter",
      city: "Jaipur",
      facePhotoBase64: "",
      emergencyPhone: "+919900110000",
      idProofLast4: "7890",
      status: "PENDING",
      otpHash: "",
      approvedBy: "",
      rejectedReason: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Applicant CANNOT self-approve or pre-populate otpHash
  await assertFails(
    applicantDb.collection("delivery_requests").doc(applicantEmail).set({
      uid: applicantUid,
      email: applicantEmail,
      name: "Suresh Yadav",
      phone: "+919900112233",
      vehicle: "Scooter",
      city: "Jaipur",
      facePhotoBase64: facePhoto,
      emergencyPhone: "+919900110000",
      idProofLast4: "7890",
      status: "APPROVED_OTP_SENT",
      otpHash: "fakehash",
      approvedBy: applicantUid,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Applicant applies cleanly with PENDING status + Face Photo + Emergency Phone + ID Last 4
  await assertSucceeds(
    applicantDb.collection("delivery_requests").doc(applicantEmail).set({
      uid: applicantUid,
      email: applicantEmail,
      name: "Suresh Yadav",
      phone: "+919900112233",
      vehicle: "Scooter",
      city: "Jaipur",
      facePhotoBase64: facePhoto,
      emergencyPhone: "+919900110000",
      idProofLast4: "7890",
      status: "PENDING",
      otpHash: "",
      approvedBy: "",
      rejectedReason: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Other users cannot read applicant's request or list all requests
  await assertFails(nosyDb.collection("delivery_requests").doc(applicantEmail).get());
  await assertFails(applicantDb.collection("delivery_requests").get());

  // Applicant CANNOT activate /delivery_partners before CEO/Employee grants OTP
  await assertFails(
    applicantDb.collection("delivery_partners").doc(applicantEmail).set({
      email: applicantEmail,
      name: "Suresh Yadav",
      phone: "+919900112233",
      vehicle: "Scooter • Jaipur",
      facePhotoBase64: facePhoto,
      emergencyPhone: "+919900110000",
      idProofLast4: "7890",
      codLimitInr: 3000.0,
      active: true,
      online: true,
      activationOtpHash: "random",
      addedBy: CEO_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // CEO approves Suresh & issues 6-digit OTP (plaintext in company-only delivery_otp_codes, hash in delivery_requests)
  const joinOtpHash = "7c4a8d09ca3762af61e59520943dc26494f8941b7c4a8d09ca3762af61e59520";
  await assertSucceeds(
    ceoDb.collection("delivery_requests").doc(applicantEmail).update({
      status: "APPROVED_OTP_SENT",
      otpHash: joinOtpHash,
      approvedBy: CEO_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    ceoDb.collection("delivery_otp_codes").doc(applicantEmail).set({
      email: applicantEmail,
      riderName: "Suresh Yadav",
      otp: "654321",
      createdAt: now,
    })
  );

  // Applicant & outsider CANNOT read company-only /delivery_otp_codes
  await assertFails(applicantDb.collection("delivery_otp_codes").doc(applicantEmail).get());
  await assertFails(nosyDb.collection("delivery_otp_codes").doc(applicantEmail).get());

  // Applicant CANNOT self-activate without face photo or with wrong OTP hash
  await assertFails(
    applicantDb.collection("delivery_partners").doc(applicantEmail).set({
      email: applicantEmail,
      name: "Suresh Yadav",
      phone: "+919900112233",
      vehicle: "Scooter • Jaipur",
      facePhotoBase64: "",
      codLimitInr: 3000.0,
      active: true,
      online: true,
      activationOtpHash: joinOtpHash,
      addedBy: CEO_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Applicant CAN atomically self-activate with exact CEO-issued OTP hash + Face Photo via batch
  const batch = applicantDb.batch();
  batch.set(applicantDb.collection("delivery_partners").doc(applicantEmail), {
    email: applicantEmail,
    name: "Suresh Yadav",
    phone: "+919900112233",
    vehicle: "Scooter • Jaipur",
    facePhotoBase64: facePhoto,
    emergencyPhone: "+919900110000",
    idProofLast4: "7890",
    codLimitInr: 3000.0,
    active: true,
    online: true,
    activationOtpHash: joinOtpHash,
    addedBy: CEO_UID,
    createdAt: now,
    updatedAt: now,
  });
  batch.update(applicantDb.collection("delivery_requests").doc(applicantEmail), {
    status: "ACTIVATED",
    updatedAt: new Date(Date.now() - 300),
  });
  await assertSucceeds(batch.commit());

  // Activated rider CAN toggle own online/offline duty shift, CANNOT escalate or change active/codLimitInr
  await assertSucceeds(
    applicantDb.collection("delivery_partners").doc(applicantEmail).update({
      online: false,
      updatedAt: new Date(Date.now() - 150),
    })
  );
  await assertFails(
    applicantDb.collection("delivery_partners").doc(applicantEmail).update({
      codLimitInr: 50000.0,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Mandatory customer phone enforcement, CEO-authorized Employee RBAC (OTP/Dispatch/COD), and Rider COD cash settlement ledger", async () => {
  const ceoDb = ceoContext().firestore();
  const empEmail = "priya.staff@gmail.com";
  const empUid = "emp_priya_1";
  const empDb = testEnv.authenticatedContext(empUid, {
    email: "Priya.Staff@gmail.com",
    email_verified: true,
  }).firestore();
  const outsiderDb = testEnv.authenticatedContext("outsider_1", {
    email: "outsider@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const riderEmail = "vikram.rider@gmail.com";
  const riderDb = testEnv.authenticatedContext("vikram_uid", {
    email: riderEmail,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);
  const facePhoto = "TRIVOKART_RIDER_FACE_JPEG_BASE64_VERIFIED_PHOTO_0123456789ABCDEF";

  // 1. Customer profile MUST include phone >= 8 chars
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Sharma",
      email: "alice@gmail.com",
      phone: "",
      addressLine: "42 MG Road",
      city: "Bengaluru",
      state: "Karnataka",
      pincode: "560001",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 2. Non-CEO CANNOT register employees or self-grant employee status
  const empPayload = {
    email: empEmail,
    name: "Priya Verma",
    phone: "+919822233344",
    role: "DISPATCH_MANAGER",
    active: true,
    addedBy: CEO_UID,
    createdAt: now,
    updatedAt: now,
  };
  await assertFails(empDb.collection("staff_employees").doc(empEmail).set({ ...empPayload, addedBy: empUid }));
  await assertFails(outsiderDb.collection("staff_employees").doc(empEmail).set(empPayload));
  await assertSucceeds(ceoDb.collection("staff_employees").doc(empEmail).set(empPayload));

  // Employee can read own employee record, CANNOT list all employees or add another employee
  await assertSucceeds(empDb.collection("staff_employees").doc(empEmail).get());
  await assertFails(empDb.collection("staff_employees").get());

  // 3. Employee CAN issue 6-digit Rider OTP & invite/approve riders, while outsider CANNOT
  const empOtpHash = "8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92";
  await assertFails(
    outsiderDb.collection("delivery_otp_codes").doc(riderEmail).set({
      email: riderEmail,
      riderName: "Vikram Singh",
      otp: "123456",
      createdAt: now,
    })
  );
  await assertSucceeds(
    empDb.collection("delivery_requests").doc(riderEmail).set({
      uid: "pending_invite",
      email: riderEmail,
      name: "Vikram Singh",
      phone: "+919877766655",
      vehicle: "Bike",
      city: "Jaipur",
      status: "APPROVED_OTP_SENT",
      otpHash: empOtpHash,
      approvedBy: empUid,
      rejectedReason: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    empDb.collection("delivery_otp_codes").doc(riderEmail).set({
      email: riderEmail,
      riderName: "Vikram Singh",
      otp: "123456",
      createdAt: now,
    })
  );
  await assertSucceeds(empDb.collection("delivery_otp_codes").get());

  // Rider activates with Employee-issued OTP + live Face Photo
  const actBatch = riderDb.batch();
  actBatch.set(riderDb.collection("delivery_partners").doc(riderEmail), {
    email: riderEmail,
    name: "Vikram Singh",
    phone: "+919877766655",
    vehicle: "Bike • Jaipur",
    facePhotoBase64: facePhoto,
    emergencyPhone: "+919877700001",
    idProofLast4: "5544",
    codLimitInr: 3000.0,
    active: true,
    online: true,
    activationOtpHash: empOtpHash,
    addedBy: empUid,
    createdAt: now,
    updatedAt: now,
  });
  actBatch.update(riderDb.collection("delivery_requests").doc(riderEmail), {
    facePhotoBase64: facePhoto,
    emergencyPhone: "+919877700001",
    idProofLast4: "5544",
    status: "ACTIVATED",
    updatedAt: new Date(Date.now() - 400),
  });
  await assertSucceeds(actBatch.commit());

  // 4. Employee is STRICTLY DENIED from CEO Vault, logs, UPI bank settings, and catalog pricing
  await assertFails(empDb.collection("admin_config").doc("security").get());
  await assertFails(empDb.collection("admin_logs").get());
  await assertFails(
    empDb.collection("store_settings").doc("upi_merchant").set({
      upiId: "hacker@okaxis",
      payeeName: "Diverted",
      merchantNote: "Spoof",
      updatedBy: empUid,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(empDb.collection("products").doc("prod_emp").set(sampleProductPayload(empUid)));

  // 5. Seed product & COD order, Employee assigns Vikram, Vikram picks up & delivers with 4-digit OTP, then submits COD settlement
  await assertSucceeds(
    ceoDb.collection("products").doc("prod_1").set(sampleProductPayload(CEO_UID, { priceInr: 1299.0, stockCount: 10 }))
  );
  await assertSucceeds(
    aliceDb.collection("orders").doc("ord_cod_1").set(
      sampleOrderPayload(ALICE_UID, {
        paymentMethod: "COD",
        paymentStatus: "PENDING_COD",
        paymentRef: "COD-PAY-ON-DELIVERY",
        upiTxnRef: "",
        codSettledToCompany: false,
      })
    )
  );
  // Employee CANNOT alter paymentStatus on orders
  await assertFails(
    empDb.collection("orders").doc("ord_cod_1").update({
      paymentStatus: "PAID",
      updatedAt: new Date(Date.now() - 350),
    })
  );

  // Employee assigns Vikram + pickupLocation + initial 4-digit OTP hash + private customer OTP
  const doorOtpHash = "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08";
  const doorstepOtpHash = "a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3";
  await assertSucceeds(
    empDb.collection("orders").doc("ord_cod_1").update({
      status: "PACKING",
      courierPartner: "Trivokart Delivery",
      assignedRiderEmail: riderEmail,
      assignedRiderName: "Vikram Singh",
      assignedRiderPhone: "+919877766655",
      assignedRiderFaceBase64: facePhoto,
      pickupLocation: "Trivokart Hub, MI Road Jaipur",
      deliveryOtpHash: doorOtpHash,
      trackingNote: "Assigned to Vikram Singh",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(
    empDb.collection("users").doc(ALICE_UID).collection("delivery_otps").doc("ord_cod_1").set({
      orderId: "ord_cod_1",
      otp: "4829",
      riderName: "Vikram Singh",
      createdAt: now,
    })
  );
  // Employee CANNOT read customer's private OTP subcollection
  await assertFails(empDb.collection("users").doc(ALICE_UID).collection("delivery_otps").doc("ord_cod_1").get());

  // Vikram picks up -> SHIPPED, generates doorstep OTP upon reaching customer -> SMS/delivery_otps, then delivers with OTP -> DELIVERED & PAID
  await assertSucceeds(
    riderDb.collection("orders").doc("ord_cod_1").update({
      status: "SHIPPED",
      trackingNote: "Out for delivery",
      updatedAt: new Date(Date.now() - 250),
    })
  );
  // Rider CANNOT read Alice's private OTP doc, even after generating it
  await assertSucceeds(
    riderDb.collection("orders").doc("ord_cod_1").update({
      deliveryOtpHash: doorstepOtpHash,
      deliveryOtpEnteredHash: "",
      otpSentByRider: true,
      trackingNote: "Doorstep Delivery OTP sent to customer SMS",
      updatedAt: new Date(Date.now() - 230),
    })
  );
  await assertSucceeds(
    riderDb.collection("users").doc(ALICE_UID).collection("delivery_otps").doc("ord_cod_1").set({
      orderId: "ord_cod_1",
      otp: "7391",
      riderName: "Vikram Singh",
      createdAt: now,
    })
  );
  await assertFails(riderDb.collection("users").doc(ALICE_UID).collection("delivery_otps").doc("ord_cod_1").get());
  await assertSucceeds(
    riderDb.collection("orders").doc("ord_cod_1").update({
      status: "DELIVERED",
      paymentStatus: "PAID",
      deliveryOtpEnteredHash: doorstepOtpHash,
      trackingNote: "Delivered + COD Collected",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Vikram CANNOT create pre-verified settlement; submits PENDING_VERIFY
  await assertFails(
    riderDb.collection("cod_settlements").doc("settle_spoof").set({
      riderEmail,
      riderName: "Vikram Singh",
      amountInr: 1299.0,
      paymentMode: "COMPANY_UPI",
      referenceCode: "UTR999888777",
      orderIds: ["ord_cod_1"],
      status: "VERIFIED",
      verifiedBy: "vikram_uid",
      notes: "Spoof",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    riderDb.collection("cod_settlements").doc("settle_1").set({
      riderEmail,
      riderName: "Vikram Singh",
      amountInr: 1299.0,
      paymentMode: "COMPANY_UPI",
      referenceCode: "UTR999888777",
      orderIds: ["ord_cod_1"],
      status: "PENDING_VERIFY",
      verifiedBy: "",
      notes: "Deposited via Company UPI",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Rider CANNOT self-verify settlement; Employee atomically verifies settlement & clears order COD liability
  await assertFails(
    riderDb.collection("cod_settlements").doc("settle_1").update({
      status: "VERIFIED",
      verifiedBy: "vikram_uid",
      updatedAt: new Date(Date.now() - 100),
    })
  );
  const settleBatch = empDb.batch();
  settleBatch.update(empDb.collection("cod_settlements").doc("settle_1"), {
    status: "VERIFIED",
    verifiedBy: empUid,
    notes: "UTR matched in Company Bank",
    updatedAt: new Date(Date.now() - 100),
  });
  settleBatch.update(empDb.collection("orders").doc("ord_cod_1"), {
    codSettledToCompany: true,
    codSettlementRef: "UTR999888777",
    codVerifiedBy: empUid,
    updatedAt: new Date(Date.now() - 100),
  });
  await assertSucceeds(settleBatch.commit());
});

test("CEO-Only Secret & Password Vault (/ceo_secret_vault) strictly isolated from employees, riders, customers, and spoofed accounts", async () => {
  const ceoDb = ceoContext().firestore();
  const spoofDb = spoofedCeoContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  const empEmail = "manager.vault@gmail.com";
  const empDb = testEnv.authenticatedContext("emp_vault_1", { email: empEmail, email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    ceoDb.collection("staff_employees").doc(empEmail).set({
      email: empEmail,
      name: "Vault Blocked Employee",
      phone: "+919800001122",
      role: "OPERATIONS_EXECUTIVE",
      active: true,
      addedBy: CEO_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  const secretPayload = {
    title: "CEO Vault Master Password",
    category: "COMPANY_SYSTEM",
    usernameOrId: CEO_EMAIL,
    cipherSecret: "U2FsdGVkX19EncryptedSecretPayloadBase64Example==",
    ivHex: "0123456789abcdef01234567",
    portalUrl: "Trivokart CEO Console",
    notes: "Auto-synced master vault password",
    systemKey: "CEO_MASTER_PASSWORD",
    updatedBy: CEO_UID,
    createdAt: now,
    updatedAt: now,
  };

  // Non-CEO actors (customers, active employees, spoofed email_verified=false) are strictly denied
  await assertFails(aliceDb.collection("ceo_secret_vault").doc("system_master").set(secretPayload));
  await assertFails(empDb.collection("ceo_secret_vault").doc("system_master").set(secretPayload));
  await assertFails(spoofDb.collection("ceo_secret_vault").doc("system_master").set(secretPayload));

  // Invalid IV or category rejected even for CEO
  await assertFails(
    ceoDb.collection("ceo_secret_vault").doc("bad_iv").set({
      ...secretPayload,
      ivHex: "short",
    })
  );

  // Verified CEO creates, lists, updates, and deletes vault credentials
  await assertSucceeds(ceoDb.collection("ceo_secret_vault").doc("system_master").set(secretPayload));
  await assertSucceeds(ceoDb.collection("ceo_secret_vault").get());

  // Employee and customer still cannot read or list after creation
  await assertFails(empDb.collection("ceo_secret_vault").doc("system_master").get());
  await assertFails(empDb.collection("ceo_secret_vault").get());
  await assertFails(aliceDb.collection("ceo_secret_vault").doc("system_master").get());

  await assertSucceeds(
    ceoDb.collection("ceo_secret_vault").doc("system_master").update({
      cipherSecret: "NewRotatedEncryptedSecretPayloadBase64Value==",
      ivHex: "fedcba9876543210fedcba98",
      notes: "Password updated by CEO",
      updatedBy: CEO_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(ceoDb.collection("ceo_secret_vault").doc("system_master").delete());
});



