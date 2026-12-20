#!/usr/bin/env node
/**
 * Host-side Appium smoke test for the installed Wecandoit Android app.
 * Requires an already booted emulator, installed Appium 2 + UiAutomator2 driver,
 * and APPIUM_URL / APP_PACKAGE / APP_ACTIVITY environment variables.
 */
import fs from "node:fs";

const base = (process.env.APPIUM_URL || "http://127.0.0.1:4723/wd/hub").replace(/\/$/, "");
const packageName = process.env.APP_PACKAGE || "ai.storyteller.craftanything";
const activityName = process.env.APP_ACTIVITY;
if (!activityName) throw new Error("APP_ACTIVITY must be resolved from the installed APK.");

async function request(path, options = {}) {
  const response = await fetch(base + path, {
    ...options,
    headers: { "Content-Type": "application/json", ...(options.headers || {}) },
  });
  const text = await response.text();
  let payload;
  try { payload = text ? JSON.parse(text) : {}; } catch { payload = { raw: text }; }
  if (!response.ok || payload.value?.error) {
    throw new Error(`Appium ${options.method || "GET"} ${path} failed: HTTP ${response.status} ${text.slice(0, 2000)}`);
  }
  return payload;
}

let sessionId;
try {
  const created = await request("/session", {
    method: "POST",
    body: JSON.stringify({
      capabilities: {
        alwaysMatch: {
          platformName: "Android",
          "appium:automationName": "UiAutomator2",
          "appium:deviceName": "Wecandoit CI Emulator",
          "appium:udid": process.env.ANDROID_SERIAL || "emulator-5554",
          "appium:appPackage": packageName,
          "appium:appActivity": activityName,
          "appium:appWaitActivity": "*",
          "appium:noReset": true,
          "appium:newCommandTimeout": 120,
          "appium:uiautomator2ServerLaunchTimeout": 120000,
          "appium:adbExecTimeout": 120000
        }
      }
    })
  });
  sessionId = created.value?.sessionId;
  if (!sessionId) throw new Error("Appium did not return a WebDriver session ID.");

  const source = await request(`/session/${sessionId}/source`);
  const xml = source.value;
  if (typeof xml !== "string" || xml.length < 20 || !xml.includes("<hierarchy")) {
    throw new Error("Appium returned no usable Android UI hierarchy.");
  }
  const screenshot = await request(`/session/${sessionId}/screenshot`);
  if (typeof screenshot.value !== "string" || screenshot.value.length < 100) {
    throw new Error("Appium returned no screenshot.");
  }
  const output = process.env.RUNNER_TEMP || ".";
  const safeName = packageName.replace(/[^A-Za-z0-9_.-]/g, "_");
  fs.writeFileSync(`${output}/appium-${safeName}-smoke.png`, Buffer.from(screenshot.value, "base64"));
  fs.writeFileSync(`${output}/appium-${safeName}-hierarchy.xml`, xml);
  console.log(`APPIUM_SMOKE_OK session=${sessionId} package=${packageName} activity=${activityName} hierarchyBytes=${xml.length}`);
} finally {
  if (sessionId) {
    await request(`/session/${sessionId}`, { method: "DELETE" }).catch(error => {
      console.error("Appium session cleanup warning:", error.message);
    });
  }
}
