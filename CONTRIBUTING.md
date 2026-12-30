# Contributing to Photok

Everybody is free to contribute to Photok.
However, there are a few guidelines you should respect.

## General

1. If you want to contribute, please ensure, that I am able to contact you in any way.
3. USE the PR template and fill out all of it.
4. If you haven't contributed already, you may add an entry in `contributors.json` in the android assets, to be added to the "Credits" section in the app.
5. An of course, please read the code of conduct and stick to it.

## Using AI

Using AI as an assistant is fine, but you are the developer. You make the decisions, review every line and test it on a device or emulator yourself.

- Your agent must follow [AGENTS.md](AGENTS.md).
- Say in the PR which tool and model you used and how.
- PRs from fully autonomous agents will be closed.

## Translations

If you want to help translate Photok you are very welcome to do so.

**Translation guidelines:**
- Use informal wording when mentioning the user. For example in german its always "du" and never "sie".
- Also use direct wording. Example: 
    - DO: "Enable notification permission to receive this notification"
    - DONT: "Please enable notification permission to receive this notification"

**Improve an existing language**

There are several `strings.xml`  files in `core/src/main/res/values[your_language]/strings.xml`.
In these files un-translated texts are marked with `<!-- TODO -->`. Translate these and remove the marker.
Open a Pull Request with your new text.

Some texts are marked `<!-- TODO: machine translated | EN: ... -->` instead. Those were pre-translated by a machine and have never been checked by a human, so they are still counted as un-translated. The `EN:` part is the original English text the machine translated from. Correct the translation if needed and remove the whole comment.

[Example](https://github.com/leonlatsch/Photok/pull/411)

**Add a new language**

Adding a new language is about the same process as editing an existing one.

You will need to create a new file in `core/src/main/res/values[your_language]/strings.xml`
*Copy* the contents of the english `strings.xml` and translate them.
Open a Pull Request with your new text.

The folder name of Android string files is formatted as the following:

- without region variant: values-[locale]
- with region variant: values-[locale]-r[region]
- For example: values-en, values-en-rGB, values-el-rGR.

[Example](https://github.com/leonlatsch/Photok/pull/344)

## New Features

Please ask in the issue before you start working on a new feature, even if the issue is already open. Some features are reserved for Photok Pro, and I don't want you to waste your time.

New features should be implemented respecting the following guidelines:
- Use Jetpack Compose for UI and Navigation 3 for navigation
- Use [Clean Architecture](https://cdn-media-1.freecodecamp.org/images/oVVbTLR5gXHgP8Ehlz1qzRm5LLjX9kv2Zri6) as a Guideline (data/domain/ui)
- Orient yourself on existing features for code style, etc.
