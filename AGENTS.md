# Agent guide

Chat with Work for Android: a Hotwire Native shell around the Rails app at
`crmne/chatwithwork` (private), whose `AGENTS.md` describes the product, the
Live Wire design system and the chat UI. Read the README here first, then
`docs/server-contract.md` and the iOS app's contract it builds on
(`crmne/chatwithwork-ios`, `docs/server-contract.md`).

## Working style

- Work on the default branch for maintainer-directed work. Do not create a
  branch or pull request unless asked. Pull requests remain required for
  outside contributions.
- Keep history linear: one focused commit per topic, no merge commits.
- Keep changes within the requested scope and preserve existing behavior
  unless the task changes it.
- Never commit secrets, keystores, `google-services.json` or API keys: the
  repository is public. Signing comes from environment variables or Gradle
  properties (README, "Signing").
- Never use em dashes in user-facing text (UI strings, docs, commit
  messages): commas, colons, parentheses or full stops.

## Architecture rules

- One activity (`MainActivity`) with one navigator, whose root is the
  place showing (the organization's home, Decisions, a chat, a list: the
  path configuration's `replace_root` rules), and the sidebar (`sidebar/`) in a `DrawerLayout`. Changes of
  session or organization reset the navigator rather than patching
  screens. The sidebar is the server's own sidebar page in a web view
  (`SidebarWebView`, docs/server-contract.md, "The sidebar page"), so a
  change to it needs no release; the native sidebar, which draws only what
  the server's JSON says, is the fallback for servers without the page.
  Visibility and permissions stay on the server.
- Screens are `WebFragment` (pushed or the root) and `WebModalFragment` (modal),
  chosen by the path configuration's `uri`. Modals stay full-screen
  fragments: Hotwire Native's bottom-sheet fragments have no top app bar,
  and bridge components that put actions there crash in them. Inside its
  fragment a modal is Material 3's full-screen dialog (`ModalFrame`,
  `ModalMotion`), a dialog on medium and expanded windows. New chat and
  New bot are pages, not modals (path configuration v4): pushed from a
  page, the place (the root) from the sidebar and from outside, and the
  chat their question starts replaces their screen in place
  (`NewChatHandOff`, docs/server-contract.md, section 5).
- Top app bar actions go through `ToolbarComponent`, one menu group per
  component, so components never remove each other's items.
- A bridge component's name, events and payload keys are a contract with
  the Rails app and the iOS app. Change one only together with
  `docs/server-contract.md`, its test in `BridgeMessagesTest`, and a note
  for the iOS app (`crmne/chatwithwork-ios`), whose `web/controllers/bridge/`
  holds the Stimulus controllers both apps share. Where Joe Masilotti's
  bridge-components has the component, keep his messages and only add
  optional keys.
- Never key native behavior off a title or label: they're translated.
  Use where something is (the root screen), an index, a URL, or a
  stable `nativeAction` from the payload.
- Path configuration rules live in
  `app/src/main/assets/json/path-configuration.json`; the server serves a
  copy as `/configurations/android_v4.json` (the version `AppConfig.kt`
  names), which replaces the bundled one at launch. Change both, keep the rules in step with iOS's, and keep
  `PathConfigurationTest` passing.
- Colors come from Live Wire's tokens in `res/values/colors.xml` (and
  `values-night`), type is Geist, icons are Material Symbols (the
  composer's web search compass and an answer's Stop are the web's own
  Phosphor icons, `ic_compass`, the same glyph on and off, and `ic_stop_fill`,
  and so is Decisions' signpost, `ic_signpost` and its shortcut's glyph). No dynamic color. Check UI changes in light and dark mode.
- The launcher icons stay in `mipmap-anydpi-v26`: bridge-components ships
  its demo app's icons there, and only the same folder overrides them.
- Pin dependencies to exact releases in `gradle/libs.versions.toml`, never
  to a branch or a range.

## Building and testing

- `./gradlew testDebugUnitTest lintDebug spotlessCheck assembleDebug
  assembleStaging assembleRelease` is what CI runs. Lint fails the build on
  any error.
- Agents run Gradle through Takt, in the image in `.devcontainer/` (README,
  "Checks through Takt"), never in their own session. Linux machines there
  have no Android SDK of their own; bump the image's SDK packages with
  `compileSdk` and the Android Gradle Plugin.
- Try changes on an emulator against the iOS repository's playground
  (README, "The playground") or a local Rails app, and against staging for
  signed-out flows. Development builds simulate pushes from adb
  (`docs/push-notifications.md`).
- Never claim a platform or flow was tested unless it was actually run, and
  say whether it ran against the playground, a local server or staging.
- Run emulators headless when working remotely (`emulator -no-window`), on
  the Macs, never on the Linux machines that build.

<!-- github-automation: release-notes -->
## Releases

This section is maintained account-wide by
[crmne/github-automation](https://github.com/crmne/github-automation) and is
replaced when that policy changes. Do not edit it here. If it does not fit this
repository, say so in a review or issue, and put repository-specific release
steps in a separate section, which takes precedence.

Never use em dashes in new or edited user-facing writing, including release
titles, release notes, and agent responses. Use commas, colons, parentheses,
or full stops. Existing text does not need to change just to follow this.

The rest of this section applies only when this repository publishes GitHub
releases. If it has none, skip it, and do not add tags, release workflows, or
release-notes files just to follow it.

Do not cut a release for every fix. Work accumulates on the default branch
until there is something substantial to announce: a feature, or a batch of
fixes worth a changelog entry. The exception is a regression in something just
released, which goes out as soon as it is fixed.

Before writing release notes, read the previous two stable releases and match
their style. If there are fewer, read the most recent releases that exist,
including prereleases, and follow their format.

- Start with a short plain-language summary, followed by a download line when
  the project ships binaries.
- Include screenshots or short videos of the main user-visible changes.
  Capture only synthetic demo content, never real user data. Host the media
  where earlier releases do, such as release assets or files beside the notes.
- Use `New` and `Fixed` sections as applicable, and `Known limitations` when
  there are any. Lead each item with a bold user-facing result and credit who
  did what with issue or pull request numbers ("By @x; thanks @y"),
  acknowledging reporters separately from implementers.
- Include a `Thanks` section listing contributors and reporters, and end with
  `**Full changelog**:` and a link comparing the previous tag.
- Write about what changed for the user, not the commit history. Describe
  known limitations honestly.

Every release description is these hand-written notes, never a list generated
by GitHub, a changelog tool, or commit subjects. Commit the notes before
tagging, in the repository's existing release-notes location, or as
`packaging/release-notes/vX.Y.Z.md` when it has none. Any publishing path that
uses the committed file works, for example `softprops/action-gh-release` with
`body_path` and `generate_release_notes: false`, `gh release create
--notes-file`, GoReleaser's `--release-notes`, or `gh release edit
--notes-file` when another step creates the release.

If the release path still generates its notes, switching it to the committed
file is part of preparing the next release. Make a missing notes file stop the
release before any tag or release is created.

A release is not finished until every image, video, and download link in its
notes loads. Upload the release media right after the release is published and
before announcing it, then open the published release and check every image
and link.
<!-- /github-automation: release-notes -->

<!-- github-automation: pull-requests -->
## Pull requests

This section is maintained account-wide by
[crmne/github-automation](https://github.com/crmne/github-automation) and is
replaced when that policy changes. Do not edit it here. If it does not fit this
repository, say so in a review or issue, and put repository-specific rules in a
separate section, which takes precedence.

Review evidence stays out of the repository. Before-and-after screenshots,
captures, comparison pages, recordings, and anything else made to show
reviewers a change go in the pull request description or its comments: attach
the files there, or link a page published elsewhere. Only media the project
itself uses, such as documentation figures, release-note images, and app
assets, belongs in the repository.

Dependencies come from their package registry, such as crates.io, RubyGems, or
npm, or from repositories the maintainer controls, under `github.com/crmne/`
or this repository's own organization. A git dependency, or a patch, override,
or replace entry, may point only at such a repository, and adding or changing
one needs the maintainer's explicit approval. Never point a dependency at a
contributor's fork or any other source the maintainer does not control. When a
dependency needs a fix, send it upstream and ask the maintainer to carry it in
a fork they control until a release includes it.

Reviewers treat either problem in a pull request as a blocker.
<!-- /github-automation: pull-requests -->
