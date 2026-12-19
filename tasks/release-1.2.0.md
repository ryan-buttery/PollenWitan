# PollenWitan 1.2.0 release preparation

The [milestone](https://github.com/ryan-buttery/PollenWitan/milestone/4) has ten completed issues. Device testing passed on `da363cd` after the calendar contrast adjustment. The [device checklist](device-testing-1.2.0.md) covers each feature.

| Area | Completed work |
| --- | --- |
| Dashboard | #14 weather, #108 pull-to-refresh, #15 weekly recap, #18 discovery insights |
| Calendar | #13 seasonal timeline and high-contrast intensity bars |
| Notifications | #17 per-profile peak timing and adjustable lead time |
| Medication | #87 hourly reminder validation, #21 comparisons in Trends |
| Diary | #86 daily notes and JSON backup support, #117 Polish severity labels |

Longer history (#9) and symptom prediction (#19) are assigned to [1.3.0](https://github.com/ryan-buttery/PollenWitan/milestone/5).

## Release checklist

- [x] Integrate the milestone features on `rel/1.2.0`.
- [x] Set version name `1.2.0` and version code `16`.
- [x] Complete device testing and record [lessons learned](lessons.md).
- [x] Prepare the [release notes](release-notes-1.2.0.md).
- [ ] Merge into `master` with a merge commit and push annotated tag `v1.2.0`.
- [ ] Verify the production signature and checksum in the GitHub draft.
- [ ] Publish the approved release and close the milestone.
