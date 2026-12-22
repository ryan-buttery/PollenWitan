# PollenWitan 1.3.0 · Android device test plan

**Status** — Device testing passed on `30d76fb`, including the final Symptom Trends retest. The checklist below is retained for repeat testing. Record the build commit, phone, Android version, launcher, grid, language and text size. For failures, include steps and a redacted screenshot. Use fictional health data throughout.

## Final Trends retest

- [ ] Select 12 months. Confirm the four choices are 7 days, 30 days, 90 days and 12 months. The previous calendar year should still be available in Allergy report.
- [ ] Check the first and last date labels on each graph at normal and enlarged text sizes. Dates should remain readable without overlapping.
- [ ] Look for partial and full confirmations on the medication chart. Tap a diary day with no dose confirmations on another graph and check that its detail card omits the medication percentage.
- [ ] Check a range with no confirmed doses, then one with only dose records. The chart should disappear in the first case and show recorded days in the second.

## Installation and setup

1. Download the signed-debug-apk artifact from the GitHub Actions run. Extract the ZIP and check the APK against its accompanying SHA-256 file. The app ID is `com.ryan.pollenwitan.debug`.
2. **Back up the previous debug app before uninstalling it.** GitHub generates a new signing key per run. A signature conflict may require removing the old debug app and restoring a backup. Leave the production app installed. To test an in-place upgrade, build 1.2.0 and 1.3.0 with the same local debug key.
3. Start with one profile, a default location and no diary. Add a second profile with a long name and a different location well over 11 km away. Track all six allergens on one profile and one on the other. Give them different thresholds. Assign medication to just one.
4. For historical tests, import a test backup with entries in the previous December and current January, at least two weeks of symptom scores and confirmed doses. Include a profile name with an ampersand and angle brackets, plus a distinctive private diary note.

## First pass · widget (#137)

One widget uses Glance SizeMode.Exact. It preserves the receiver and adapts to launcher-reported width and height, including older launchers. Separate picker presets would duplicate placements. A fixed set of responsive sizes could miss useful intermediate widths.

| Layout | Example at normal text size | Expected information |
| --- | --- | --- |
| Compact | 140 × 80 dp | High · Birch 72 |
| Standard | 360 × 105 dp with three readings | Profile and refresh, location, fetch time, AQI, highest severity and current readings |
| Expanded | 360 × 200 dp | Standard plus current / peak pairs, medication progress and available wind and rain |

- [ ] With three allergens, medication, fresh readings and weather at default font size, shrink the full-width widget one row at a time. Check that the expanded layout still shows peaks, medication and weather at two rows and the standard layout shows all three readings at one row where the launcher provides the dimensions above. Confirm refresh still works. Record the smallest height for each layout.
- [ ] On a **five-column grid**, drag from four columns to five and back at constant height. Repeat at short and tall heights. Check full names, extra readings per row or wider labels, correct alignment and no clipped values. Resize vertically through all three layouts. Repeat at both extremes on a second launcher with a four-column grid.
- [ ] Repeat with English and Polish, light and dark themes and enlarged text. Verify the highest severity against the chosen profile’s thresholds. Confirm the label is understandable without colour. Check all six readings, medication progress after confirmation and refresh, and missing weather fields.
- [ ] Pin the widget to the second profile in Settings. Switch the dashboard to the first. Refresh, then restore the default widget profile. Check the location and values. Tap the body to open the app. Use refresh in both larger layouts. Verify that same-key upgrades retain the widget.
- [ ] With network inspection enabled, resize repeatedly between background refreshes. Expect no requests from resizing. Disconnect, refresh with cached readings older than an hour, then try with an empty cache. Expect a stale warning or unavailable state. Check no profile, no tracked allergens and missing readings separately. Reconnect and refresh.

## Forecast, diary and launcher

- [ ] **Compare locations (#20)** — With one location, expect setup guidance. Add a distinct profile location. In Forecast → Compare locations, verify today through day four, all six allergens and AQI. Compare against each individual forecast. Higher peaks get ▲, ties get no marker and missing data gets a dash. Swap sides and try a third location. Check network traces with two uncached locations for overlapping requests. Disconnect while both caches are fresh, then test one uncached location and retry online.
- [ ] **Tomorrow (#19)** — With fewer than seven rated diary days, expect insufficient data. Test a profile tracking only birch. Using a fixture with tomorrow’s peak at 10, days at 8 and 12 with scores 1 and 4 and five other days outside the interval should give 2.5/5 from two days. The automated test covers this fixture if live weather differs. Check no matches, missing peaks and a second tracked allergen. Edit a matching day, return to Forecast and check the result. Switch profiles rapidly and refresh.
- [ ] **Shortcuts (#26)** — Long-press after initial setup, after closing the app, while it is running and after reboot. Today’s pollen opens Dashboard. Log symptoms opens today’s check-in for the active profile. Rename and switch the profile, then check the label and saved diary owner. Open the same shortcut twice. Verify notification destinations and first-run legal and onboarding screens still work.

## Medical history and sharing

- [ ] **Last year (#9)** — In Symptom Trends select 12 months. Check this spring’s entries in December and exclude entries on or before the same date a year ago. Check that the numbered year chip appears only in the report. Tap a recorded day, change profiles and return to 7, 30 and 90 days. Check CSV still includes older entries.
- [ ] **Medication adherence** — Use a short run of dose confirmations inside a 12-month range. Verify the bars span only recorded days, including partial doses. Tap the first and last bars and check the dates. Confirm there are no overlapping date labels. Undo the last confirmation on a day and check it disappears. With no confirmations the chart should be hidden.
- [ ] **Allergy report (#22)** — In airplane mode open Settings → Allergy report. Verify the default 30 days includes today. Try 90 days, 12 months, the numbered previous calendar year, a single day, a reversed range, future dates and invalid input. Only valid ranges should enable sharing.
- [ ] Share HTML to a local destination, open it offline and preview printing. Check name, asthma, personal thresholds, weekly scores, logged days and best/worst weeks. Each day counts once regardless of how many symptoms were rated. Missing days carry no score.
- [ ] Check confirmed doses against medication history. Estimated totals use the current schedule. Compare suggestions and correlations with the corresponding screens for matching dates. Check sparse data and an empty profile. Confirm special characters display literally, private notes and other profiles are absent, and cancelling sharing leaves stored data intact.
- [ ] Run the [1.2 regression checks](device-testing-1.2.0.md), especially dark-mode calendar contrast, notifications, diary notes and backup restore.

## Sign-off

Log pass, fail or blocked for each checkbox. Treat wrong-profile data, misleading missing readings, lost history, crashes and unintended sharing as release blockers. Keep the milestone open until the device checks are reviewed.
