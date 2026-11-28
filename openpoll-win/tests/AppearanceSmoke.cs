using System;
using System.Drawing;
using System.Linq;
using System.Threading.Tasks;
using System.Windows.Forms;
using MultiPollStudio.UI;

namespace MultiPollStudio.Tests
{
    static partial class UiSmoke
    {
        static ToolStripMenuItem AppearanceOption(MainForm main, string name)
        {
            return main.MainMenuStrip.Items.OfType<ToolStripMenuItem>()
                .SelectMany(top => top.DropDownItems.OfType<ToolStripMenuItem>())
                .SelectMany(sub => sub.DropDownItems.OfType<ToolStripMenuItem>()).Single(item => item.Name == name);
        }

        // No connection, simulator or chart required. Exercise the actual menus, forms and HKCU settings.
        static async Task Appearance(MainForm main)
        {
            await Until(() => main.Active != null);
            Check("appearance defaults", AppearanceOption(main, "ThemeSystem").Checked && AppearanceOption(main, "LayoutClassic").Checked);
            main.SetWriteProtected(true);
            var first = main.Active;
            first.Doc.Aliases[0] = "Temperature";
            first.Rebuild();
            first.MarkDirty();
            int poll = first.PollId;
            var second = main.NewWindow();
            first.SetBounds(0, 0, 500, 340);
            second.SetBounds(280, 190, 470, 290);
            first.Activate();
            first.Grid.CurrentCell = first.Grid[1, 2];
            var cell = first.Grid.CurrentCell;
            var bar = main.Controls.OfType<ToolStrip>().Single(b => b.Name == "CommandToolbar");
            var nav = main.Controls.Find("PollNavigator", false).Single();
            foreach (string layout in new[] { "Classic", "Modern" })
            {
                AppearanceOption(main, "Layout" + layout).PerformClick();
                foreach (string theme in new[] { "System", "White", "Dark" })
                {
                    AppearanceOption(main, "Theme" + theme).PerformClick();
                    string name = layout + "-" + theme;
                    Check(name + " independent choices", AppearanceOption(main, "Layout" + layout).Checked && AppearanceOption(main, "Theme" + theme).Checked);
                    Check(name + " window navigator", nav.Visible == (layout == "Modern"));
                    Check(name + " preserves target and selection", main.Active == first && main.Windows.Count() == 2 && first.PollId == poll && first.Grid.CurrentCell == cell);
                    Check(name + " preserves offline safeguards", main.Engine.WriteProtected && !main.Engine.Running && !bar.Items["fc06"].Enabled);
                    Check(name + " preserves unsaved document", first.Dirty && first.Doc.Aliases[0] == "Temperature");
                    if (theme != "System" && !SystemInformation.HighContrast)
                        Check(name + " themes both grids", first.Grid.DefaultCellStyle.BackColor.GetBrightness() < .5f == (theme == "Dark")
                            && second.Grid.DefaultCellStyle.BackColor == first.Grid.DefaultCellStyle.BackColor);
                    Shot(main, "appearance-" + name.ToLowerInvariant() + ".png");
                }
            }
            var list = nav.Controls.OfType<ListBox>().Single();
            list.SelectedItem = second;
            Check("navigator activates selected target", main.Active == second);
            using (var d = new ConnectionDialog(main.ConnSettings))
            {
                d.Show(main);
                Check("new connection dialog inherits dark palette", d.BackColor == main.BackColor && d.ForeColor == main.ForeColor);
                Shot(d, "appearance-dark-connection.png");
                AppearanceOption(main, "ThemeWhite").PerformClick();
                Check("open connection dialog follows live change", d.BackColor == main.BackColor && d.ForeColor == main.ForeColor);
            }
            using (var restarted = new MainForm())
                Check("restart restores both axes", AppearanceOption(restarted, "ThemeWhite").Checked && AppearanceOption(restarted, "LayoutModern").Checked);
        }
    }
}
