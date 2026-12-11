<!--
  JR NetBeans Pilot (jrnetbeanspilot) - Copyright 2026 Jose Rodriguez Arroyo
  Developer: Jose Rodriguez Arroyo <jrpcone@gmail.com> - https://microrepair.net
  Licensed under the Apache License, Version 2.0. SPDX-License-Identifier: Apache-2.0
-->

# JR NetBeans Pilot

A NetBeans plugin that sends your question to the **Microsoft Copilot app for Windows** and puts the code from the answer into the file you are editing: at the cursor, or in place of the selected code.

The **Copilot Agent** window turns the chat into a coding agent. It sends the file you're editing together with its related files (for Laravel: views, controllers, models, routes...), reads the complete files Copilot answers with, and writes them into your project after you review a diff. It also sends Copilot the files it asks for, and one click undoes everything it wrote.

It's the NetBeans companion of [JR Copilot Code](https://github.com/jorodriguezpr/jrcopilotcode) (VS Code) and uses the same bridge. It works with both Copilot screens: the work (Microsoft 365) one and the consumer one for personal accounts.

## Requirements

- Windows 10 or 11.
- NetBeans **21 or newer**.
- The Microsoft Copilot app (`copilotapp.exe`), installed and signed in.

## Install

1. Download `jrnetbeanspilot-<version>.nbm`.
2. In NetBeans: **Tools → Plugins → Downloaded → Add Plugins...**, choose the `.nbm` file, then **Install**.
3. The plugin is not signed, so NetBeans asks you to confirm. Choose **Continue**.

## Use

| What | How |
|---|---|
| Ask and insert code | **Ctrl+Alt+Shift+C**, the editor's right-click menu, or **Tools → Copilot App** |
| Ask and show the answer | **Ctrl+Alt+Shift+E** (the answer opens in **Window → Output → Copilot App**) |
| Insert the last answer's code again | Tools → Copilot App |
| Start a new Copilot chat | Tools → Copilot App |
| Restart Copilot with accessibility | Tools → Copilot App |
| Check the connection | Tools → Copilot App |

1. Put the cursor where the code should go, or select code you want changed. The selected code, the file name and the language are sent along with your question.
2. Type the question. **Enter** sends it; **Shift+Enter** adds a new line.
3. While Copilot answers, its window stays visible on top, because Copilot pauses its answer when it's completely covered. The keyboard stays in NetBeans. A progress bar with a cancel button shows at the bottom right.
4. The code goes in with the indentation of the line it lands on, as one undo step: **Ctrl+Z** removes it. If the answer has several code blocks, you choose one, or all of them.

The first time, the plugin offers to restart the Copilot app with accessibility on (`--force-renderer-accessibility`), because without it Copilot's chat can't be read. Your chats are kept.

## Copilot Agent window

**Window → Copilot Agent** (or **Ctrl+Alt+Shift+A**, or Tools → Copilot App → Copilot Agent) opens a chat with Copilot that knows your project. Copilot can only chat, so the plugin does the rest: it collects the files, applies Copilot's answer to your project, and fetches the files Copilot asks for.

1. **Context.** Open the file you're working on. The window shows it plus its related files, which all go along with your question. Use **Files...** to untick some or add others.

   | Laravel file you're editing | Related files sent with it |
   |---|---|
   | View (`resources/views/...blade.php`) | controllers that render it, views that extend or include it, its layout, components and partials, the models those controllers use, routes that show it |
   | Controller | the views it renders, the models and form requests it uses, the routes that point to it |
   | Model | controllers that use it, its migration, factory and policy |
   | `routes/*.php` | the controllers and views in it |

   Other projects: files pulled in with relative `require`/`include` (PHP) or `import` (JavaScript/TypeScript), and classes found through composer's PSR-4 map. The first question of a chat also carries a short list of the project's files, so Copilot knows where things are. Later questions in the same chat send only new or changed files.
2. **Ask.** Type your request, for example *improve this layout and make the menu responsive*. With **Agent** ticked, Copilot is told to answer with the complete content of every file it creates or changes, each one starting with its path (`// FILE: app/Http/Controllers/HomeController.php`).
3. **Review.** **Review and apply** lists the files Copilot wants to create, update or delete, with a side-by-side diff. Updates that look partial (a "rest of the code unchanged" comment, or much shorter than the current file) and deletions start unticked. Nothing is written until you press **Apply selected**.
4. **Undo.** After applying, **Undo these changes** puts every file back and removes the files it created.

More:

- **Files Copilot asks for.** When Copilot writes `NEED FILE: path`, the plugin sends that file, either when you click the button or automatically (see Options), up to 3 rounds per question.
- **Commands.** Commands Copilot suggests (`RUN: php artisan migrate`) are shown with a Copy button. The plugin never runs them.
- **Single code blocks.** Every block also has **Insert at cursor**, **Copy** and **Open**.
- **Safe paths.** Files are only written inside the project folder.
- **New chat.** Starts a new chat in the Copilot app. The next question sends the project files again.
- **Size limit.** Copilot's chat box has a size limit. Questions are kept under 18,000 characters of project files by default; a 22,700-character question was tested and worked. Files that don't fit are only named, and Copilot can ask for them.

## Settings

**Tools → Options → Miscellaneous → Copilot App**

| Setting | Default |
|---|---|
| Path to `copilotapp.exe` | `C:\Program Files (x86)\Microsoft\Copilot\Application\copilotapp.exe` |
| Answer timeout | 180 s |
| Instruction added to code questions | "Answer with the complete code in a single fenced code block." |
| Insert mode | `auto` (at the cursor / replace the selection) or `clipboard` |
| Several code blocks | `pick`, `all` or `first` |
| Copilot closed or not readable | `ask`, `always` or `never` restart it |
| Send the selected code | on |
| New Copilot chat for every question | off |
| Copilot Agent: project files per question | 18,000 characters |
| Copilot Agent: related files found and ticked | 8 |
| Copilot Agent: project file list | 1,500 characters |
| Copilot Agent: when Copilot asks for files | `ask` (a Send button), `always` or `never` |
| Copilot Agent: most file-request rounds per question | 3 |

## How it works

The Copilot app has no API. The plugin runs a PowerShell script (`copilot-bridge.ps1`, shipped inside the plugin) that uses Windows UI Automation:

- It pastes your question into Copilot's chat box and presses Enter. It types only after confirming that the keyboard focus really is in that chat box.
- It waits until the answer is finished and its code blocks are loaded. HTML answers shown as a live preview are switched to the code view first.
- It reads the code blocks with their language, hands the keyboard back to NetBeans, and restores your clipboard.

## Troubleshooting

| Message | What to do |
|---|---|
| `LAUNCH_TIMEOUT` | Open Copilot yourself and check that it's signed in and shows a chat box. |
| `NOT_ACCESSIBLE` | Use **Tools → Copilot App → Restart Copilot with Accessibility**. |
| `FOCUS_FAILED` | Something took the keyboard while the question was being pasted. Nothing was sent; ask again. |
| `COPILOT_ERROR` | Copilot shows "Unable to load the content". Wait a few minutes; Copilot may be limiting requests. |
| `TIMEOUT` | Raise the timeout in the settings, or check what Copilot shows. |

Details of every run are in **Window → Output → Copilot App**.

## Build

Needs JDK 17+ and Maven 3.9+:

```
powershell -ExecutionPolicy Bypass -File build.ps1
```

The plugin is written to `dist\jrnetbeanspilot-<version>.nbm`. `mvn test -Djrpilot.live=true` checks the connection to the Copilot app; `-Djrpilot.ask=true` also sends it one test question.

## License

Apache License 2.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE).

Developer: **Jose Rodriguez Arroyo**, <https://microrepair.net>, [github.com/jorodriguezpr](https://github.com/jorodriguezpr)

Microsoft and Copilot are trademarks of Microsoft Corporation. This project is not affiliated with or endorsed by Microsoft, and NetBeans is a trademark of the Apache Software Foundation.
