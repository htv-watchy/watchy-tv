# AGENTS.md: watchy-tv facts for every agent

## Design
- Figma file: [Watchy TV](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV)
- Shared Figma file (palette and shared tokens): [Watchy](https://www.figma.com/design/p5OUFkxEnG3T8aSXC7Gpf9/Watchy), in the main watchy repo
- Figma file key: `g74EMUh3kNgtF0ZIgDID7J`; working page node: `<node-id>` (fill in once the working page exists)
- Palette source: Android `android/app/src/main/res/values/colors.xml` (+ `res/color/*.xml` state lists); Tizen hex values in `tizen/css/style.css`
- Theme file: Android `res/values/styles.xml` (`Theme.Watchy`) and `Fonts` in `Ui.kt`; Tizen `tizen/css/style.css`
- Code Connect targets: none (Views in code, Tizen HTML); app-bridge maps components to builder functions in bridge notes
- Figma fields: research → ui-researcher · frames/prototype → canvas-designer · layout → ui-layout-engineer · type → type-designer · color → color-designer · a11y notes → a11y-designer · review notes → design-reviewer · Code Connect → app-bridge

## Integrations
- Auth contract: `../watchy/docs/pi-auth-service.md` (summary in `docs/app-map.md` → Auth contract). Updates: GitHub releases/latest of `htv-watchy/watchy-tv`.
- Plans: `docs/integrations/<provider>-plan.md` (template `.claude/templates/integration-plan.md`; must be APPROVED before any integration work)

## Layers
Stack rules live in `.claude/LAYERS.md`; add overrides here in the same table format.

## QA
- Plan directory: `.qa/` (gitignored)
- Default test budget per slice: 12
- Base branch: `main`
- Levels, doubles and commands: `.claude/LAYERS.md` → QA

## Commands
- Android compile: `cd android && ./gradlew compileDebugKotlin`
- Android lint: `cd android && ./gradlew lintDebug`
- Android test: `cd android && ./gradlew testDebugUnitTest`
- Android screenshots: `cd android && ./gradlew recordPaparazziDebug` (record) · `verifyPaparazziDebug` (verify)
- Android build: `cd android && ./gradlew assembleRelease -PappVersion=<x.y.z>`
- Tizen check: `node --check tizen/js/app.js && node --check tizen/js/boot.js && npx --yes acorn --ecma5 --silent tizen/js/app.js && bash -n tizen/package.sh && node --test tizen/test/`
- Tizen package: `cd tizen && VERSION=<x.y.z> ./package.sh [profile]` · install: `./install.sh <tv-ip> <profile>`

## Project conventions
- Map of files, functions and contracts: `docs/app-map.md`.
- Android: Views built in code with `Ui.kt` helpers; state in Activity/View fields + `lifecycleScope`; navigation by Activities and Intents; native View focus.
- Tizen: one ES5 IIFE in `js/app.js` with its own helpers, spatial focus nav (`move(dir)`), `render()` signature diff keeping focus by `data-key`.
- Both TVs implement the same product: a behaviour change lands on both unless the task says otherwise.

## Hard rules
- Never build a stream key into an app; never log the secret (use `channelKey`); a stream 404 never signs the user out.
- Tizen stays strict ES5 with no build step; OTA ships only `app.js` + CSS (new DOM needs a fallback, new fonts are woff).
- Release asset names (`.apk`, `watchy-tizen-ota.json`) and the Android signing key stay stable.
- No new dependencies without the user's approval. Never edit sibling repos (`../watchy*`).

## Git
- Commits: agents   (agents = subagents commit their own files, no push · user = nobody but the user commits)
- Format: Conventional Commits `<type>(<scope>): <summary>`; subagent trailer `Co-Authored-By: Claude <agent-name> <noreply@anthropic.com>`
- Branches: `<type>/<task-id>-<slug>`, created by the main agent only
- Scopes: `android`, `tizen`, `player`, `guide`, `home`, `updater`, `ci`, `deps`

## Behavior rules format
| ID | Rule | Edge cases | Status |
| --- | --- | --- | --- |
