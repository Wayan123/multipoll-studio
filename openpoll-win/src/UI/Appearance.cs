using System;
using System.Drawing;
using System.Runtime.InteropServices;
using System.Windows.Forms;
using Microsoft.Win32;

namespace MultiPollStudio.UI
{
    enum Ink { Normal, Muted, Warning, Error, Success }

    sealed class InstrumentPalette
    {
        public static InstrumentPalette Current = new InstrumentPalette(false, false, true);
        public readonly bool Dark, Modern, Native;
        public readonly Color Surface, Field, Workspace, Header, Stripe, Text, Muted, Accent, Selected,
                              SelectedText, Line, Hover, Error, Warning, Success, Alarm, AlarmWarning;
        public readonly ToolStripRenderer Renderer;

        static Color Rgb(int rgb) { return Color.FromArgb(unchecked((int)0xff000000) | rgb); }

        public InstrumentPalette(bool dark, bool modern, bool native)
        {
            Dark = dark; Modern = modern; Native = native;
            Surface = native ? SystemColors.Control : Rgb(dark ? 0x1c282c : 0xf4f7f6);
            Field = native ? SystemColors.Window : Rgb(dark ? 0x142023 : 0xffffff);
            Workspace = native ? SystemColors.AppWorkspace : Rgb(dark ? 0x10191c : 0xdce6e4);
            Header = native ? SystemColors.Control : Rgb(dark ? 0x2a3c40 : 0xe1ebe9);
            Stripe = native || !modern ? Field : Rgb(dark ? 0x1b292d : 0xf4f8f7);
            Text = native ? SystemColors.ControlText : Rgb(dark ? 0xe5efed : 0x1d302f);
            Muted = native ? SystemColors.GrayText : Rgb(dark ? 0xb0c1bf : 0x4a6160);
            Accent = native ? SystemColors.HotTrack : Rgb(dark ? 0x70ddce : 0x00645d);
            Selected = native ? SystemColors.Highlight : Rgb(dark ? 0x24665e : 0x07675f);
            SelectedText = native ? SystemColors.HighlightText : Color.White;
            Line = native ? SystemColors.ControlDark : Rgb(dark ? 0x405457 : 0xc3d2d0);
            Hover = native ? SystemColors.Highlight : Rgb(dark ? 0x355050 : 0xd1e6e2);
            Error = Rgb(dark ? 0xffaaa5 : 0xa51c26); Warning = Rgb(dark ? 0xffc87a : 0x894900);
            Success = Rgb(dark ? 0x94dda5 : 0x126932);
            Alarm = Rgb(dark ? 0x6c3038 : 0xffcdcd); AlarmWarning = Rgb(dark ? 0x5d451e : 0xffecb3);
            if (native && SystemInformation.HighContrast)
            {
                Error = Warning = Success = SystemColors.ControlText;
                Alarm = AlarmWarning = SystemColors.Info;
            }
            if (!native) Renderer = new StripRenderer(this);
        }

        public Color InkColor(Ink role)
        {
            switch (role)
            {
                case Ink.Muted: return Muted;
                case Ink.Warning: return Warning;
                case Ink.Error: return Error;
                case Ink.Success: return Success;
                default: return Text;
            }
        }

        public static void SetInk(Control control, Ink role)
        {
            control.Tag = role;
            control.ForeColor = Current.InkColor(role);
        }

        public static bool WindowsDark()
        {
            const string key = @"HKEY_CURRENT_USER\Software\Microsoft\Windows\CurrentVersion\Themes\Personalize";
            object value = Registry.GetValue(key, "AppsUseLightTheme", null);
            return value is int ? (int)value == 0 : SystemColors.Window.GetBrightness() < 0.5f;
        }

        public void Apply(Control c)
        {
            if (c is MdiClient) { c.BackColor = Workspace; return; } // Children apply their own window chrome.
            if (c is ToolStrip)
            {
                var strip = (ToolStrip)c;
                strip.BackColor = Surface;
                strip.ForeColor = Text;
                if (Native) strip.RenderMode = ToolStripRenderMode.ManagerRenderMode;
                else strip.Renderer = Renderer;
                foreach (ToolStripItem item in strip.Items)
                {
                    var drop = item as ToolStripDropDownItem;
                    if (drop != null && drop.HasDropDownItems) Apply(drop.DropDown);
                }
                return;
            }
            if (c.ContextMenuStrip != null) Apply(c.ContextMenuStrip);
            bool field = c is TextBoxBase || c is ListControl || c is UpDownBase || c is ListView;
            c.ForeColor = c.Tag is Ink ? InkColor((Ink)c.Tag) : Text;
            if (c is Form || field) c.BackColor = field ? Field : Surface;
            var combo = c as ComboBox;
            if (combo != null) combo.FlatStyle = Native ? FlatStyle.Standard : FlatStyle.Flat;
            var buttons = c as ButtonBase;
            if (buttons != null)
            {
                buttons.FlatStyle = Native ? FlatStyle.Standard : FlatStyle.Flat;
                buttons.BackColor = Native ? SystemColors.Control : c is Button ? Header : Surface;
                buttons.UseVisualStyleBackColor = Native;
                buttons.FlatAppearance.BorderColor = Line;
                buttons.FlatAppearance.MouseOverBackColor = Hover;
                buttons.FlatAppearance.CheckedBackColor = Hover;
            }
            var link = c as LinkLabel;
            if (link != null)
            {
                link.LinkColor = Native ? SystemColors.HotTrack : Accent;
                link.ActiveLinkColor = link.LinkColor;
                link.VisitedLinkColor = link.LinkColor;
            }
            if (c is DataGridView || field) return;
            foreach (Control child in c.Controls) Apply(child);
        }

        sealed class StripRenderer : ToolStripProfessionalRenderer
        {
            readonly InstrumentPalette _p;
            public StripRenderer(InstrumentPalette p) : base(new StripColors(p)) { _p = p; RoundedEdges = false; }
            protected override void OnRenderItemText(ToolStripItemTextRenderEventArgs e)
            {
                e.TextColor = e.Item.Enabled ? e.Item.ForeColor : _p.Muted;
                base.OnRenderItemText(e);
            }
            protected override void OnRenderArrow(ToolStripArrowRenderEventArgs e)
            {
                e.ArrowColor = e.Item.Enabled ? _p.Text : _p.Muted;
                base.OnRenderArrow(e);
            }
        }

        sealed class StripColors : ProfessionalColorTable
        {
            readonly InstrumentPalette p;
            public StripColors(InstrumentPalette palette) { p = palette; }
            public override Color ToolStripGradientBegin { get { return p.Surface; } }
            public override Color ToolStripGradientMiddle { get { return p.Surface; } }
            public override Color ToolStripGradientEnd { get { return p.Surface; } }
            public override Color MenuStripGradientBegin { get { return p.Surface; } }
            public override Color MenuStripGradientEnd { get { return p.Surface; } }
            public override Color StatusStripGradientBegin { get { return p.Surface; } }
            public override Color StatusStripGradientEnd { get { return p.Surface; } }
            public override Color ToolStripDropDownBackground { get { return p.Surface; } }
            public override Color ImageMarginGradientBegin { get { return p.Surface; } }
            public override Color ImageMarginGradientMiddle { get { return p.Surface; } }
            public override Color ImageMarginGradientEnd { get { return p.Surface; } }
            public override Color OverflowButtonGradientBegin { get { return p.Header; } }
            public override Color OverflowButtonGradientMiddle { get { return p.Header; } }
            public override Color OverflowButtonGradientEnd { get { return p.Header; } }
            public override Color MenuItemSelected { get { return p.Hover; } }
            public override Color MenuItemSelectedGradientBegin { get { return p.Hover; } }
            public override Color MenuItemSelectedGradientEnd { get { return p.Hover; } }
            public override Color MenuItemPressedGradientBegin { get { return p.Header; } }
            public override Color MenuItemPressedGradientMiddle { get { return p.Header; } }
            public override Color MenuItemPressedGradientEnd { get { return p.Header; } }
            public override Color ButtonSelectedGradientBegin { get { return p.Hover; } }
            public override Color ButtonSelectedGradientMiddle { get { return p.Hover; } }
            public override Color ButtonSelectedGradientEnd { get { return p.Hover; } }
            public override Color ButtonPressedGradientBegin { get { return p.Header; } }
            public override Color ButtonPressedGradientMiddle { get { return p.Header; } }
            public override Color ButtonPressedGradientEnd { get { return p.Header; } }
            public override Color ButtonCheckedGradientBegin { get { return p.Hover; } }
            public override Color ButtonCheckedGradientMiddle { get { return p.Hover; } }
            public override Color ButtonCheckedGradientEnd { get { return p.Hover; } }
            public override Color CheckBackground { get { return p.Hover; } }
            public override Color CheckSelectedBackground { get { return p.Header; } }
            public override Color CheckPressedBackground { get { return p.Header; } }
            public override Color MenuBorder { get { return p.Line; } }
            public override Color ToolStripBorder { get { return p.Line; } }
            public override Color MenuItemBorder { get { return p.Accent; } }
            public override Color ButtonSelectedBorder { get { return p.Accent; } }
            public override Color SeparatorDark { get { return p.Line; } }
            public override Color SeparatorLight { get { return p.Surface; } }
        }
    }

    class AppearanceForm : Form
    {
        InstrumentPalette _applied;
        [DllImport("dwmapi.dll")]
        static extern int DwmSetWindowAttribute(IntPtr hwnd, int attribute, ref int value, int size);

        internal void RefreshAppearance()
        {
            var p = InstrumentPalette.Current;
            if (p == _applied || IsDisposed) return;
            _applied = p;
            SuspendLayout();
            try
            {
                p.Apply(this);
                ApplyChrome(p);
                if (IsHandleCreated && !IsMdiChild && Environment.OSVersion.Platform == PlatformID.Win32NT)
                {
                    int dark = p.Dark ? 1 : 0;
                    DwmSetWindowAttribute(Handle, 20, ref dark, sizeof(int));
                }
            }
            finally { ResumeLayout(true); }
            Invalidate(true);
        }

        protected virtual void ApplyChrome(InstrumentPalette palette) { }
        protected override void OnLoad(EventArgs e) { RefreshAppearance(); base.OnLoad(e); }
        protected override void OnVisibleChanged(EventArgs e)
        {
            base.OnVisibleChanged(e);
            if (Visible && IsHandleCreated) RefreshAppearance();
        }
    }
}
