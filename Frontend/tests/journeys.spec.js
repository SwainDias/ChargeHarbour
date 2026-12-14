import { expect, test } from "@playwright/test";

const password = "System-Test-2026!";

async function signIn(page, email, secret) {
  await page.getByRole("button", { name: "Sign in", exact: true }).click();
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password").fill(secret);
  await page
    .getByRole("button", { name: "Sign in", exact: true })
    .last()
    .click();
}

function localDateTime(date) {
  return new Date(date.getTime() - date.getTimezoneOffset() * 60000)
    .toISOString()
    .slice(0, 19);
}

async function holdSlot(page, code, start) {
  const dialog = page.getByRole("dialog");
  await page.getByRole("button", { name: "Check slots for " + code }).click();
  await dialog
    .getByLabel("Search from (local time)")
    .fill(localDateTime(start));
  await dialog.getByRole("button", { name: "Find slots" }).click();
  await dialog
    .getByRole("button", { name: / · AVAILABLE$/ })
    .first()
    .click();
  await expect(dialog.getByText("Slot is available")).toBeVisible();
  await dialog.getByRole("button", { name: "Hold this slot" }).click();
  await expect(dialog).toBeHidden();
  await expect(page.getByLabel("Reservation status")).toHaveText("PENDING");
}

test("operator and driver complete persisted charging and cancellation journeys", async ({
  browser,
  page,
}) => {
  const unique = Date.now().toString(36).toUpperCase();
  const name = "System Station " + unique;
  const code = "SYS-" + unique;
  const email = "system-" + unique.toLowerCase() + "@example.test";
  const adminContext = await browser.newContext();
  try {
    const admin = await adminContext.newPage();
    await admin.goto("/");
    await signIn(admin, "admin@example.test", "DemoAdmin-2026!");
    await expect(
      admin.getByRole("heading", { name: "Station management" }),
    ).toBeVisible();
    await expect(admin.getByText("Live updates connected")).toBeVisible();
    await admin.getByRole("button", { name: "New station" }).click();
    await admin.getByLabel("Code", { exact: true }).fill(code);
    await admin.getByLabel("Station name").fill(name);
    await admin.getByLabel("Address", { exact: true }).fill("Test Road");
    await admin.getByLabel("City", { exact: true }).fill("Mumbai");
    await admin.getByLabel("Site power limit (kW)").fill("90");
    await admin
      .getByRole("button", { name: "Add station", exact: true })
      .click();
    await admin.getByRole("button", { name: "Manage " + name }).click();
    await admin.getByRole("button", { name: "Edit station" }).click();
    await admin.getByLabel("Site power limit (kW)").fill("120");
    await admin.getByRole("button", { name: "Save station" }).click();
    await admin.getByRole("button", { name: "New charger" }).click();
    await admin.getByLabel("Code", { exact: true }).fill("SYS-01");
    await admin.getByLabel("Charger power (kW)").fill("60");
    await admin.getByLabel("Price per kWh").fill("18");
    await admin.getByRole("button", { name: "Add charger" }).click();
    await admin.getByRole("button", { name: "Edit SYS-01" }).click();
    await admin.getByLabel("Price per kWh").fill("19");
    await admin.getByRole("button", { name: "Save charger" }).click();
    await admin.getByLabel("Status for SYS-01").selectOption("MAINTENANCE");
    await expect(admin.getByText("0 / 1 operational chargers")).toBeVisible();
    await admin.getByLabel("Status for SYS-01").selectOption("AVAILABLE");
    await expect(admin.getByText("1 / 1 operational chargers")).toBeVisible();

    await page.goto("/");
    await page
      .getByRole("button", { name: "Find a station", exact: true })
      .first()
      .click();
    await expect(
      page.getByRole("heading", { name: "BKC Charge Harbour" }),
    ).toBeVisible();
    await signIn(page, email, password);
    await expect(page.getByRole("alert")).toContainText(/invalid/i);
    await page.getByRole("button", { name: "Create an account" }).click();
    await page.getByLabel("Display name").fill("System Driver");
    await page.getByLabel("Password").fill(password);
    await page
      .getByRole("button", { name: "Create account", exact: true })
      .click();
    await expect(page.getByText("Live updates connected")).toBeVisible();
    await expect(
      page.getByRole("button", { name: "Station management" }),
    ).toHaveCount(0);
    await page.getByRole("button", { name: "System Driver" }).click();
    await page.getByLabel("Display name").fill("Updated Driver");
    await page.getByRole("button", { name: "Save profile" }).click();
    await expect(page.getByText("Profile saved.")).toBeVisible();
    await page.reload();
    await expect(
      page.getByRole("button", { name: "Updated Driver" }),
    ).toBeVisible();
    await page
      .getByRole("button", { name: "Find a station", exact: true })
      .first()
      .click();
    await page.getByLabel("Search by station or city").fill(name);
    await page
      .getByRole("button", { name: "View chargers at " + name })
      .click();
    await expect(page.getByText("CCS2 · 60 kW · INR 19/kWh")).toBeVisible();
    await page.getByLabel("Connector").selectOption("NACS");
    await expect(
      page.getByText("No chargers match this connector."),
    ).toBeVisible();
    await page.getByLabel("Connector").selectOption("CCS2");

    const start = new Date(Date.now() + 22_000);
    await holdSlot(page, "SYS-01", start);
    await page.getByRole("button", { name: "Confirm reservation" }).click();
    await expect(page.getByLabel("Reservation status")).toHaveText("CONFIRMED");
    await expect(
      admin.getByRole("button", { name: /Reservation #.*CONFIRMED/ }),
    ).toBeVisible();
    await new Promise((resolve) =>
      setTimeout(resolve, Math.max(0, start.getTime() - Date.now() + 300)),
    );
    await page.getByRole("button", { name: "Check in" }).click();
    await expect(page.getByLabel("Reservation status")).toHaveText(
      "CHECKED_IN",
    );
    await page.getByRole("button", { name: "Start charging" }).click();
    await expect(page.getByLabel("Reservation status")).toHaveText("CHARGING");
    await expect(
      page.getByRole("heading", { name: "Charging session" }),
    ).toBeVisible();
    await page.getByRole("button", { name: "Complete charging" }).click();
    await expect(page.getByLabel("Reservation status")).toHaveText("COMPLETED");
    await expect(
      admin.getByText("0 active sessions · 1 completed sessions"),
    ).toBeVisible();

    await page.getByRole("button", { name: "Charging activity" }).click();
    await page.getByRole("button", { name: / · COMPLETED$/ }).click();
    await expect(page.getByText(/Estimated cost INR/)).toBeVisible();
    await page
      .getByRole("button", { name: "Find a station", exact: true })
      .click();
    await page.getByLabel("Search by station or city").fill(name);
    await page
      .getByRole("button", { name: "View chargers at " + name })
      .click();
    await holdSlot(page, "SYS-01", new Date(Date.now() + 3_600_000));
    await page.getByRole("button", { name: "Cancel reservation" }).click();
    await expect(page.getByLabel("Reservation status")).toHaveText("CANCELLED");
    await page.getByRole("button", { name: "Updated Driver" }).click();
    await page.getByRole("button", { name: "Sign out" }).click();
    await expect(
      page.getByRole("button", { name: "Reservations", exact: true }),
    ).toHaveCount(0);
  } finally {
    await adminContext.close();
  }
});
