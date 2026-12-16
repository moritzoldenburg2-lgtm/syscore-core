---
description: Verbindliche Corporate Identity & Design System Regeln (Industrial Slate) sowie Git-Workflow für SysCore Core.
---

# SysCore Core — Agent & Design Rules

## Git-Workflow (Verbindlich)
- Nach jeder abgeschlossenen und erfolgreich per `./gradlew test build` verifizierten Änderung **immer sofort committen und auf `origin` pushen** (kein manuelles Zwischen-Review vor dem Commit/Push abwarten).

## Corporate Identity & Design System
Alle UI-Screens, Widgets, Tooltips, Renderer und 16x16 Block-/Item-Texturen in diesem Repository unterliegen strikt dem **Industrial Slate Design System**:

- Zentrale Spezifikation: @[DESIGN_RULES.md](DESIGN_RULES.md)
- Zentrale UI-Implementierung: `de.mts.syscore.platform.client.ui.SysCoreUiTheme`, `SysCoreButton`, `SysCoreTabButton`, `PeriodicTableIcons`
- Textur-Generator & Asset-Prüfung: `de.mts.syscore.platform.assets.BaseTextureGenerator` und `de.mts.syscore.AssetIntegrityTest`
