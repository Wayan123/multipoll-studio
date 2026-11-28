"""Desktop appearance preferences; independent of poll documents and connections."""
from PySide6.QtGui import QColor, QPalette
from PySide6.QtWidgets import QApplication

THEMES = ("System", "White", "Dark")
DESIGNS = ("Classic", "Modern")


def preference(settings, key, choices):
    value = settings.value(f"appearance/{key}", choices[0])
    return value if value in choices else choices[0]


def apply_theme(theme: str, native_style: str) -> None:
    app = QApplication.instance()
    # Native Windows/macOS controls can ignore explicit palette roles.
    style = native_style if theme == "System" else "fusion"
    if app.style().objectName().lower() != style.lower():
        app.setStyle(style)
    if theme == "System":
        palette = QPalette()
        palette.setResolveMask(0)  # inherit the current platform palette, not a startup snapshot
    else:
        dark = theme == "Dark"
        panel = "#252e32" if dark else "#f0f3f3"
        paper = "#172023" if dark else "#ffffff"
        alternate = "#202b2e" if dark else "#eef4f3"
        ink = "#ebf2f1" if dark else "#18292c"
        muted = "#9faeb0" if dark else "#536568"
        select = "#18756e" if dark else "#00675f"
        palette = QPalette(QColor(panel))
        for role, color in (
            (QPalette.Window, panel), (QPalette.Button, panel), (QPalette.Base, paper),
            (QPalette.AlternateBase, alternate), (QPalette.WindowText, ink), (QPalette.ButtonText, ink),
            (QPalette.Text, ink), (QPalette.PlaceholderText, muted), (QPalette.Highlight, select),
            (QPalette.HighlightedText, "#ffffff"), (QPalette.Accent, select),
            (QPalette.ToolTipBase, paper), (QPalette.ToolTipText, ink),
            (QPalette.Link, "#78d7ca" if dark else "#00675f"),
            (QPalette.LinkVisited, "#c6a9e0" if dark else "#62477c"),
        ):
            palette.setColor(role, QColor(color))
        for role in (QPalette.Text, QPalette.WindowText, QPalette.ButtonText):
            palette.setColor(QPalette.Disabled, role, QColor(muted))
    app.setPalette(palette)


def modern_style(dark: bool) -> str:
    rail = "#1d292d" if dark else "#e5efee"
    ink = "#edf4f3" if dark else "#162c30"
    muted = "#b0c4c4" if dark else "#465f62"
    accent = "#76d6c7" if dark else "#006b60"
    rule = "#3c5054" if dark else "#c1d1cf"
    hover = "#30494a" if dark else "#cedfdd"
    return f"""
        QFrame#instrumentRail {{ background: {rail}; border-right: 1px solid {rule}; }}
        QFrame#instrumentRail QLabel {{ color: {ink}; }}
        QFrame#instrumentRail QLabel#railSection {{ color: {muted}; font-weight: bold; }}
        QLabel#railTitle, QLabel#registerTitle {{ font-weight: bold; }}
        QFrame#instrumentRail QToolButton {{ color: {ink}; text-align: left; padding: 5px 8px;
            border: 1px solid transparent; border-radius: 3px; }}
        QFrame#instrumentRail QToolButton:hover {{ background: {hover}; }}
        QFrame#instrumentRail QToolButton:checked {{ background: {hover}; color: {ink}; font-weight: bold; }}
        QFrame#instrumentRail QToolButton:focus {{ border: 1px solid {accent}; }}
        QFrame#instrumentRail QToolButton:disabled {{ color: {muted}; }}
        QLabel#registerTitle {{ color: {accent}; }}
        QTableWidget#registerGrid {{ gridline-color: {rule}; }}
        QTableWidget#registerGrid QHeaderView::section {{ background: {rail}; color: {ink};
            padding: 2px 5px; border: 0; border-bottom: 1px solid {rule}; border-right: 1px solid {rule}; }}
    """
