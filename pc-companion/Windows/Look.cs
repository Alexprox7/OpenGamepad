using System.Drawing.Drawing2D;
using System.Drawing.Text;
using System.Runtime.InteropServices;

namespace OpenGamepad.Companion;

/// <summary>The app's Poster theme: flat colours, thick outlines, hard shadows.</summary>
internal static class Look
{
    public static readonly Color Sky = Color.FromArgb(0x5F, 0xC9, 0xF3);
    public static readonly Color Coral = Color.FromArgb(0xFF, 0x7A, 0x5C);
    public static readonly Color Yellow = Color.FromArgb(0xFF, 0xE4, 0x5C);
    public static readonly Color Ink = Color.FromArgb(0x11, 0x11, 0x11);

    public const int Line = 3, Shadow = 6;

    private static readonly PrivateFontCollection Files = new();
    // Archivo has no Chinese or Japanese: those languages use the system's own typeface.
    private static readonly string? SystemFont = L.T("", "", "Microsoft YaHei UI", "Microsoft JhengHei UI", "Yu Gothic UI", "", "", "") is { Length: > 0 } name ? name : null;

    static Look()
    {
        foreach (var file in new[] { "Black.ttf", "Medium.ttf" })
        {
            using var stream = typeof(Look).Assembly.GetManifestResourceStream(file)!;
            var bytes = new byte[stream.Length];
            stream.ReadExactly(bytes);
            // GDI+ reads the font from this memory for as long as the program runs.
            var memory = Marshal.AllocCoTaskMem(bytes.Length);
            Marshal.Copy(bytes, 0, memory, bytes.Length);
            Files.AddMemoryFont(memory, bytes.Length);
        }
    }

    public static Font Title(float size) => SystemFont is null ? new Font(Family("Black"), size) : new Font(SystemFont, size * .9f, FontStyle.Bold);
    public static Font Text(float size) => SystemFont is null ? new Font(Family("Medium"), size) : new Font(SystemFont, size * .95f);

    private static FontFamily Family(string weight) => Files.Families.First(f => f.Name.EndsWith(weight));

    public static Label Label(string text, Font font, int x, int y, int width, int height, Color back) => new()
    {
        Text = text,
        Font = font,
        ForeColor = Ink,
        BackColor = back,
        Location = new Point(x, y),
        Size = new Size(width, height),
        UseMnemonic = false,
        UseCompatibleTextRendering = true, // fonts loaded from memory only work with GDI+
    };

    /// <summary>An outlined rectangle with its shadow, or without when <paramref name="flat"/>.</summary>
    public static void Box(Graphics g, Control c, Color fill, bool flat = false, bool down = false)
    {
        var scale = c.DeviceDpi / 96f;
        int line = (int)(Line * scale), shadow = flat ? 0 : (int)(Shadow * scale), at = down ? shadow : 0;
        g.Clear(c.Parent!.BackColor);
        using var ink = new SolidBrush(Ink);
        using var face = new SolidBrush(fill);
        g.FillRectangle(ink, shadow, shadow, c.Width - shadow, c.Height - shadow);
        g.FillRectangle(ink, at, at, c.Width - shadow, c.Height - shadow);
        g.FillRectangle(face, at + line, at + line, c.Width - shadow - 2 * line, c.Height - shadow - 2 * line);
    }

    /// <summary>Title bar in the window's colour on Windows 11; ignored elsewhere.</summary>
    public static void TitleBar(IntPtr window, Color colour)
    {
        var value = ColorTranslator.ToWin32(colour);
        _ = DwmSetWindowAttribute(window, 35, ref value, sizeof(int));
    }

    [DllImport("dwmapi.dll")]
    private static extern int DwmSetWindowAttribute(IntPtr hwnd, int attribute, ref int value, int size);
}

/// <summary>White card; its bounds include the shadow.</summary>
internal sealed class Card : Panel
{
    public Card(int x, int y, int width, int height)
    {
        SetBounds(x, y, width, height);
        DoubleBuffered = true;
        ResizeRedraw = true;
    }

    protected override void OnPaintBackground(PaintEventArgs e) => Look.Box(e.Graphics, this, Color.White);
}

internal sealed class PosterButton : Button
{
    private readonly bool _main;
    private bool _down;

    public PosterButton(string text, bool main, int x, int y, int width, int height)
    {
        _main = main;
        Text = text;
        Font = main ? Look.Title(14f) : Look.Text(11.5f);
        SetBounds(x, y, width, height);
        Cursor = Cursors.Hand;
        MouseDown += (_, _) => { _down = true; Invalidate(); };
        MouseUp += (_, _) => { _down = false; Invalidate(); };
    }

    protected override void OnPaint(PaintEventArgs e)
    {
        var g = e.Graphics;
        Look.Box(g, this, _main ? Look.Yellow : _down ? Look.Yellow : Color.White, flat: !_main, down: _main && _down);
        var shadow = _main ? (int)(Look.Shadow * DeviceDpi / 96f) : 0;
        var face = new Rectangle(_down ? shadow : 0, _down ? shadow : 0, Width - shadow, Height - shadow);
        g.TextRenderingHint = TextRenderingHint.AntiAliasGridFit;
        using var ink = new SolidBrush(Look.Ink);
        using var middle = new StringFormat { Alignment = StringAlignment.Center, LineAlignment = StringAlignment.Center };
        g.DrawString(Text, Font, ink, face, middle);
        if (!Focused || !ShowFocusCues) return;
        using var pen = new Pen(Look.Ink) { DashStyle = DashStyle.Dash };
        face.Inflate(-7, -7);
        g.DrawRectangle(pen, face);
    }
}
