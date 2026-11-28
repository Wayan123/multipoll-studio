"""Live appearance smoke: real widgets, two poll windows and a loopback-only slave."""
import json
import os
from pathlib import Path
from time import monotonic

import pytest

pytest.importorskip("PySide6")
from PySide6.QtCore import QSettings
from PySide6.QtGui import QAction, QPalette
from PySide6.QtTest import QTest
from PySide6.QtWidgets import QApplication

from multipoll_studio.gui import mainwindow
from multipoll_studio.gui.bridge import install
from multipoll_studio.model import PollDefinition, PollDocument
from multipoll_studio.transport import ConnectionSettings


def test_live_appearance(tmp_path, monkeypatch, tcp_slave):
    monkeypatch.setenv("QT_QPA_PLATFORM", os.environ.get("QT_QPA_PLATFORM", "offscreen"))
    app = QApplication.instance() or QApplication([])
    install()
    settings_path = str(tmp_path / "appearance.ini")
    monkeypatch.setattr(mainwindow, "QSettings", lambda *_: QSettings(settings_path, QSettings.IniFormat))
    main = mainwindow.MainWindow()
    main.show()
    app.processEvents()
    native = app.palette().color(QPalette.Window)
    out = os.environ.get("MULTIPOLL_SCREENSHOT_DIR")
    if out:
        Path(out).mkdir(parents=True, exist_ok=True)

    def select(axis, choice):
        action = main.findChild(QAction, f"{axis}_{choice.lower()}")
        assert action is not None and action.isEnabled()
        action.trigger()
        app.processEvents()
        assert action.isChecked()

    try:
        assert (main.theme, main.design) == ("System", "Classic")
        first = main.active()
        doc = PollDocument(definition=PollDefinition(function=2, quantity=4),
                           aliases={0: "Interlock", 1: "Run feedback"})
        path = tmp_path / "Discrete inputs.mpoll"
        path.write_text(json.dumps(doc.to_dict()), encoding="utf-8")
        second = main.open_path(str(path))
        main.mdi.tileSubWindows()
        second.table.setCurrentCell(1, 0)
        tcp_slave.set(3, 0, list(range(120, 130)))
        tcp_slave.set(2, 0, [1, 0, 1, 0])
        main.conn_settings = ConnectionSettings(host="127.0.0.1", tcp_port=tcp_slave.port)
        main.quick_connect()
        deadline = monotonic() + 3
        while (first.values is None or second.values is None) and monotonic() < deadline:
            QTest.qWait(20)
        assert first.values == list(range(120, 130)) and second.values == [1, 0, 1, 0]
        selected = second.table.currentItem()
        identities = [w.poll_id for w in (first, second)]
        for design in ("Classic", "Modern"):
            select("design", design)
            for theme in ("System", "White", "Dark"):
                select("theme", theme)
                assert (main.theme, main.design) == (theme, design)
                assert main.rail.isVisible() == (design == "Modern")
                assert second.footer.isVisible() == (design == "Modern")
                color = app.palette().color(QPalette.Window)
                if theme == "System":
                    assert color == native
                else:
                    assert (color.lightness() < 128) == (theme == "Dark")
                assert main.active() is second and second.table.currentItem() is selected
                assert [w.poll_id for w in main.windows()] == identities and main.engine.running
                assert not first.dirty and not second.dirty
                if out:
                    main.mdi.tileSubWindows()
                    app.processEvents()
                    assert main.grab().save(str(Path(out) / f"{design.lower()}-{theme.lower()}.png"))
        main.disconnect()
        app.processEvents()
        main.qsettings.sync()
        main.close()
        main = mainwindow.MainWindow()
        assert (main.theme, main.design) == ("Dark", "Modern")
        assert main.findChild(QAction, "theme_dark").isChecked()
        assert main.findChild(QAction, "design_modern").isChecked()
        select("theme", "System")
        select("design", "Classic")
        assert app.palette().color(QPalette.Window) == native
        assert main.windows()[0].footer.isHidden()
    finally:
        main.close()
