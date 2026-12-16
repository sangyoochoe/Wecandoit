from pathlib import Path
import shutil
import re

root = Path('craft-anything-android/app/src/main/java/ai/storyteller/craftanything')
main = root / 'MainActivity.kt'
s = main.read_text(encoding='utf-8')

# Connect the selected APK analysis evidence to the general app creator.
main_replacements = {
    'app/src/main/java/com/example/game/MainActivity.kt':
        'app/src/main/java/com/example/app/MainActivity.kt'
}
for old, new in replacements.items():
    if old not in builder_source:
        raise SystemExit("ProjectBuilder integration anchor missing: " + old)
    builder_source = builder_source.replace(old, new, 1)

builder.write_text(builder_source, encoding='utf-8')
shutil.copyfile('scripts/CraftWorkflow.kt', root / 'CraftWorkflow.kt')
shutil.copyfile('scripts/CraftAgentOrchestrator.kt', root / 'CraftAgentOrchestrator.kt')
shutil.copyfile('scripts/RemoteAndroidBuild.kt', root / 'RemoteAndroidBuild.kt')
shutil.copyfile('scripts/CraftGoalEvaluator.kt', root / 'CraftGoalEvaluator.kt')
