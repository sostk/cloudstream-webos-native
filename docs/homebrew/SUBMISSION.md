# Homebrew Channel submission (draft pull request webosbrew/apps-repo#425)

`org.csweb.tv.yml` here lists the slim package. It goes to `packages/` of
https://github.com/webosbrew/apps-repo by pull request, without its first two comment lines. It reads
`org.csweb.tv.slim.manifest.json` of the latest release, which the Release workflow makes from 1.0.0 on.

Checked 2026-12-18 with the repository's own tools, on the 1.0.0 slim package and again on 1.1.0's: `webosbrew-ipk-verify` 0.10.0 finds the
app's libraries on every firmware it knows (webOS 1.2 to 11.2). It checks what the app links to, not that it works there.

## Before submitting

- [ ] **App ID.** New apps need an ID under a domain the developer owns, or `io.github.<user>.*` /
      `com.github.<user>.*`. `org.csweb.tv` stands for csweb.org, which is not this project's. The ID would have to change in
      the app, its packages and manifests, and an app with a new ID does not see the old one's settings and library.
- [ ] **No pointers to pirate sources.** Reviewers check the source and package, not only the listing. The app bundles and
      links none, but this repository's `docs/`, `evidence/` and release notes name third-party extensions and
      repositories used for compatibility tests.
- [ ] The slim package of the listed release run on a TV: first start with its download, adding a repository, installing
      an extension, playback, an update over an older version.
- [ ] The text below is true of what you did, and the boxes are ticked by you.

## Pull request

The live text is the pull request's own; this is where it started.

Title: `Add CSWeb TV (org.csweb.tv)`

> #### Application description
>
> Adds **CSWeb TV** (`org.csweb.tv`), a native webOS app (SDL and OpenGL ES) that runs unmodified
> [CloudStream](https://github.com/recloudstream/cloudstream) extensions on the TV, in an Android runtime (Alpine's
> `art_standalone`). It is for people who use CloudStream and want it on an LG TV without another device. It is not made by
> the CloudStream project.
>
> It ships no content, no extensions and no repository addresses: the user adds repositories. Extensions are written by
> third parties and the app does not vet them. The screenshots use CloudStream's official repository (Internet Archive,
> YouTube) and Blender Foundation films.
>
> Source (GPL-3.0-or-later): https://github.com/sostk/cloudstream-webos-native
>
> **The package is the small one (27 MB).** On its first start it downloads the Android runtime (about 75 MB) from the same
> GitHub release, 64- or 32-bit to suit the TV's kernel, checks its SHA-256 and keeps it in the app's own folder. It needs
> no root and changes nothing else on the TV.
>
> #### Testing
>
> [What you ran, on which TV and version. So far: the slim package of 0.11.0 on an LG C1 (webOS 6.5.3) and in a virtual
> machine with an older, 32-bit webOS; the full package of 0.11.6, the same app code as 1.0.0, on the C1.]
>
> #### Submission checklist
>
> - [ ] I have tested this application on a real webOS TV.
> - [ ] I confirm that this submission complies with the repository rules.
>
> #### AI use
>
> - [x] This application was built with a coding agent (such as Claude Code, Copilot or Codex).
>
> Most of the code was written with Claude Code. [How you directed, reviewed and tested it.]
