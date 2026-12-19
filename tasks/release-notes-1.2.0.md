# PollenWitan 1.2.0 · Device test build

The debug app installs separately from the release app. Use a test profile or import a copy of a backup. Keep the original backup. Android may block an update over a debug app signed with a different key. Export any data you want to keep before uninstalling that older debug app.

## Device checks

- **Calendar (#13)** — Open Pollen Calendar from the drawer. Check the current month marker against the phone date. Tap each of the six bars to see food cross-reactions. Try both themes.
- **Dashboard (#14, #108)** — Switch between profiles with different locations. Pull down or tap refresh. Check wind, direction and rain chance. With the phone offline, existing readings should stay visible after a failed manual refresh. The air-quality endpoint returns null weather fields, so the Dashboard uses a separate cached Open-Meteo forecast request. Missing values appear as a dash and an entirely missing weather row is hidden.
- **Check-in (#86, #117)** — Switch to Polish and enlarge text. Confirm levels 1 and 5 show full, distinct labels. Save a multiline note, reopen the entry and check the diary. Verify a JSON backup restores the note.
- **Medication (#87)** — Try 00:00 and 23:00. Reduce the daily frequency and verify that the earliest selected times are retained. Try selecting more hours than the number of daily doses.
- **Week (#15)** — Compare a new profile with one that has a few entries. Tap the recap to open Trends. Symptom scores average each recorded day equally. Adherence uses the current reminder schedule on days with diary or dose records.
- **Medication comparisons (#21)** — Select 30 or 90 days in Trends. For each medicine, at least five diary days with a recorded dose and five without are needed. Confirm or undo a dose and check the counts. Missing logs do not establish that medication was skipped.
- **Discovery (#18)** — With sufficient history, a strong, high-confidence correlation opens the active profile’s discovery results. Dismiss one finding and restart. It should remain hidden for that profile.
- **Briefings (#17)** — Allow notifications. Choose the earliest time and a lead of 30–180 minutes. Check profiles with different tracked allergens. The largest peak relative to a personal high threshold determines timing. Missing or flat forecasts use the earliest time. WorkManager may delay notifications under Android battery restrictions.
