# Generated Android acceptance fixture

This deterministic, small generated-project fixture exercises the same acceptance contract required by the Android creator.

- User flow: enter a todo, tap Add, verify the new row and incremented count, and verify the empty state disappears.
- Mapping: `CRAFT_ACCEPTANCE_TESTS.json` links `todo_add_flow` to `GeneratedAppAcceptanceTest.testAddTodoUpdatesListAndCount`.
- Runtime verification: AndroidX UIAutomator drives the actual app UI on an emulator.
- Icon verification: an instrumentation test renders the packaged launcher icon at 32/40/48dp.

This fixture is a CI test sample, not a claim that an arbitrary user-generated project has passed.
