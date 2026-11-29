using System;
using System.Drawing;
using System.Linq;
using System.Windows.Forms;

namespace MultiPollStudio.UI
{
    sealed partial class MainForm
    {
        string _theme, _layout;
        ToolStripMenuItem _themeMenu, _designMenu;
        readonly Panel _navigator = new Panel { Name = "PollNavigator", AccessibleName = "Poll navigator", Dock = DockStyle.Left, Visible = false };
        readonly Label _windowsHeading = new Label { Text = Lang.Text("Poll windows", "Jendela polling"), Dock = DockStyle.Top, TextAlign = ContentAlignment.MiddleLeft };
        readonly ListBox _pollList = new ListBox { Dock = DockStyle.Fill, DrawMode = DrawMode.OwnerDrawFixed,
            BorderStyle = BorderStyle.None, IntegralHeight = false, AccessibleName = "Open poll windows", DisplayMember = "DisplayTitle" };
        readonly Label _route = new Label { Dock = DockStyle.Bottom, AutoEllipsis = true, TextAlign = ContentAlignment.MiddleLeft };
        bool _selecting, _appearanceReady;
        Font _navigatorTitle;

        void BuildNavigator()
        {
            _navigatorTitle = new Font(Font, FontStyle.Bold);
            _windowsHeading.Font = _navigatorTitle;
            _navigator.Width = Math.Max(174, Font.Height * 13);
            _windowsHeading.Height = Font.Height * 3;
            _windowsHeading.Padding = new Padding(10, 0, 4, 0);
            _pollList.ItemHeight = Font.Height * 2 + 12;
            _route.Height = Font.Height * 4;
            _route.Padding = new Padding(10, 2, 6, 2);
            _navigator.Controls.Add(_pollList);
            _navigator.Controls.Add(_windowsHeading);
            _navigator.Controls.Add(_route);
            _pollList.DrawItem += DrawPollEntry;
            _pollList.SelectedIndexChanged += (o, e) =>
            {
                var w = _pollList.SelectedItem as PollWindow;
                if (!_selecting && w != null && !w.IsDisposed && w != Active)
                {
                    if (w.WindowState == FormWindowState.Minimized) w.WindowState = FormWindowState.Normal;
                    w.Activate();
                }
            };
            Controls.Add(_navigator);
            ClientSizeChanged += (o, e) => SizeNavigator();
            FormClosed += (o, e) => _navigatorTitle.Dispose();
        }

        void DrawPollEntry(object sender, DrawItemEventArgs e)
        {
            if (e.Index < 0 || e.Index >= _pollList.Items.Count) return;
            var w = (PollWindow)_pollList.Items[e.Index];
            var p = InstrumentPalette.Current;
            bool selected = (e.State & DrawItemState.Selected) != 0;
            using (var brush = new SolidBrush(selected ? p.Selected : p.Surface)) e.Graphics.FillRectangle(brush, e.Bounds);
            var line = new Rectangle(e.Bounds.Left + 10, e.Bounds.Top + 4, Math.Max(1, e.Bounds.Width - 18), Font.Height + 2);
            const TextFormatFlags flags = TextFormatFlags.EndEllipsis | TextFormatFlags.NoPrefix | TextFormatFlags.SingleLine;
            TextRenderer.DrawText(e.Graphics, w.DisplayTitle, _navigatorTitle, line, selected ? p.SelectedText : p.Text, flags);
            line.Y += Font.Height + 2;
            var d = w.Doc.Definition;
            TextRenderer.DrawText(e.Graphics, "Unit " + d.SlaveId + "   /   FC " + d.Function.ToString("D2"), Font, line,
                                  selected ? p.SelectedText : p.Muted, flags);
            e.DrawFocusRectangle();
        }

        void SizeNavigator()
        {
            _navigator.Visible = _layout == "Modern" && ClientSize.Width >= _navigator.Width + Font.Height * 27;
        }

        void SyncNavigator()
        {
            if (_layout != "Modern") return;
            _selecting = true;
            try { _pollList.SelectedItem = Active; }
            finally { _selecting = false; }
            _route.Text = Active == null ? Lang.Text("No active target", "Tidak ada target aktif") : Lang.Text("Active target\n", "Target aktif\n") + TargetText(Active);
            _pollList.Invalidate();
        }

        void TrackWindow(PollWindow w)
        {
            _selecting = true;
            try { _pollList.Items.Add(w); }
            finally { _selecting = false; }
            w.TextChanged += (o, e) => _pollList.Invalidate();
            w.FormClosed += (o, e) =>
            {
                _selecting = true;
                try { _pollList.Items.Remove(w); }
                finally { _selecting = false; }
            };
        }

        void AppearanceMenu(ToolStripMenuItem view, string label, string key, string[] values)
        {
            var menu = new ToolStripMenuItem(label) { Name = key };
            if (key == "Theme") _themeMenu = menu; else _designMenu = menu;
            foreach (string choice in values)
            {
                var option = new ToolStripMenuItem(Lang.Choice(choice)) { Name = key + choice };
                option.Click += (o, e) =>
                {
                    if (key == "Theme") _theme = choice; else _layout = choice;
                    RegSet(key, choice);
                    ResolveAppearance();
                };
                menu.DropDownItems.Add(option);
            }
            view.DropDownItems.Add(menu);
        }

        void ResolveAppearance()
        {
            bool highContrast = SystemInformation.HighContrast;
            bool dark = !highContrast && (_theme == "Dark" || (_theme == "System" && InstrumentPalette.WindowsDark()));
            bool modern = _layout == "Modern";
            bool native = highContrast || (!dark && !modern && _theme == "System");
            var p = InstrumentPalette.Current;
            if (!_appearanceReady || dark != p.Dark || modern != p.Modern || native != p.Native)
            {
                InstrumentPalette.Current = new InstrumentPalette(dark, modern, native);
                if (IsHandleCreated) RefreshAppearance();
                foreach (var other in Application.OpenForms.OfType<AppearanceForm>().ToArray()) other.RefreshAppearance();
            }
            _appearanceReady = true;
            foreach (ToolStripMenuItem option in _themeMenu.DropDownItems) option.Checked = option.Name == "Theme" + _theme;
            foreach (ToolStripMenuItem option in _designMenu.DropDownItems) option.Checked = option.Name == "Layout" + _layout;
        }

        protected override void WndProc(ref Message m)
        {
            base.WndProc(ref m);
            // Theme and accessibility preference changes are broadcast to top-level windows, including while modal.
            if (_appearanceReady && (m.Msg == 0x001a || m.Msg == 0x031a || m.Msg == 0x0015) && IsHandleCreated && !IsDisposed)
                ResolveAppearance();
        }

        protected override void ApplyChrome(InstrumentPalette p)
        {
            if (_toolbar == null) return;
            SizeNavigator();
            _navigator.BackColor = _pollList.BackColor = p.Surface;
            _windowsHeading.ForeColor = p.Accent;
            _route.BackColor = p.Header;
            _route.ForeColor = p.Text;
            _targetLabel.ForeColor = p.Muted;
            foreach (ToolStripButton b in _toolbar.Items.OfType<ToolStripButton>())
            {
                bool labelled = p.Modern && (b.Name == "connect" || b.Name == "definition" || b.Name == "read");
                b.DisplayStyle = b.Name.StartsWith("fc") ? ToolStripItemDisplayStyle.Text : labelled ? ToolStripItemDisplayStyle.ImageAndText : ToolStripItemDisplayStyle.Image;
                b.Padding = p.Modern ? new Padding(4, 6, 4, 6) : new Padding(3);
            }
            RefreshToolIcons(p.Text);
            SyncNavigator();
            SyncProtection();
        }
    }
}
