# Planned-load editing

The editor is available only before a reminder has started. It changes the load name, duration (1–1440 minutes) and selected garments. A cancelled, completed, paused or running load cannot be edited, including by calling the DAO directly. Cancel and create a separate plan if membership must change after starting. This application does not control washing machines.

The editor reads the current `LaundryLoad` and member IDs together in a Room transaction at opening, rather than copying a potentially stale card/flow. `editPlannedLoad` compares both with the saved values inside its write transaction. This detects competing metadata edits, reminder transitions and membership-only edits even when the calculated temperature/cycle remain identical. No schema change is needed because the transaction compares the complete editable/state snapshot. Each main tab has its own scroll state so navigating from a deep garment list does not hide the planner.

Every save resolves current garment rows and composition. Missing, duplicate, archived and incompatible members reject. Confirmed restrictions, fabric/colour separation and all existing deterministic safety rules apply again; there is no editable temperature/cycle override. Recalculated settings never exceed the current confirmed care limits. Membership replacement and the settings update commit together. No garment fields, confirmation history or care revisions are updated.

Archived members are visible in the editor so they can be removed. A blocked current plan can therefore be repaired before starting. Unknown or restricted members can be deselected, but selecting a different member never changes the excluded garment’s instructions. An empty selection cannot be saved.

After a failed save, the editor keeps unsaved input and displays recovery guidance. It does not silently reload a changed snapshot or retry against newer saved data. Close and reopen to review the current saved load. Touch interaction is available in English/French; existing voice navigation can open the Laundry tab, but voice cannot edit loads or start reminders.

The dialog applies system/keyboard insets, keeping actions above the on-screen keyboard. Duration uses numeric input and a Done action. Keyboard/focus controllers are read inside the dialog composition so Done targets the editor’s own input window. The French UI test checks both visible actions with the keyboard open and recovery to the initial expanded layout after dismissal.

Limits: no machine programme selection, appliance control, background notification or recurring schedule is introduced. The editor is a modal with a scrolling garment list; very large wardrobes still need search/filtering. Rotation/process recreation may close the editor; only successfully saved edits persist. Independent safety-language review remains required.
