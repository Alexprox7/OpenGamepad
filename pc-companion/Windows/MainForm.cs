using System.Drawing.Drawing2D;
using System.Drawing.Text;
using QRCoder;

namespace OpenGamepad.Companion;

public sealed class MainForm : Form
{
    private const int LogHeight = 220;

    private readonly CompanionServer _server;
    private readonly ListBox _phones = new();
    private readonly TextBox _log = new();
    private readonly Label _count;

    public MainForm(CompanionServer server, AdbBridge adb)
    {
        _server = server;

        AutoScaleDimensions = new SizeF(96f, 96f);
        AutoScaleMode = AutoScaleMode.Dpi;
        Text = $"OpenGamepad Companion {Application.ProductVersion.Split('+')[0]}";
        Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath);
        BackColor = Look.Sky;
        ClientSize = new Size(880, 536);
        StartPosition = FormStartPosition.CenterScreen;

        var addresses = CompanionServer.LocalAddresses();
        var right = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right;

        // Left: the code to frame with the phone, on white because cameras need a quiet zone.
        var title = Look.Label(L.T("Collega il telefono.", "Connect your phone.", "连接手机", "連接手機", "スマホを接続"), Look.Title(30f), 24, 22, 340, 110, BackColor);
        var qrCard = new Card(32, 138, 318, 318);
        qrCard.Controls.Add(new PictureBox
        {
            Image = QrImage($"opengamepad://connect?c={string.Join("_", addresses)}_{server.Port}"),
            SizeMode = PictureBoxSizeMode.Zoom,
            Bounds = new Rectangle(17, 17, 278, 278),
            BackColor = Color.White,
            AccessibleName = L.T("Codice QR", "QR code", "二维码", "QR 碼", "QRコード"),
        });

        // Right: the other ways, then the phones.
        var wifi = Look.Label("Wi-Fi", Look.Title(15f), 388, 30, 460, 30, BackColor);
        var wifiText = Look.Label(
            L.T("Nell'app scegli PC e Wi-Fi, poi «Codice QR» o «Cerca in rete».\nA mano: ", "In the app choose PC and Wi-Fi, then “QR code” or “Search the network”.\nBy hand: ",
                "在应用中选择 PC 和 Wi-Fi，然后点“二维码”或“搜索网络”。\n手动输入：", "在 App 中選擇 PC 和 Wi-Fi，然後點「QR 碼」或「搜尋網路」。\n手動輸入：", "アプリで PC と Wi-Fi を選び、「QRコード」か「ネットワークを検索」をタップ。\n手入力：") +
            string.Join("   ", addresses.Select(a => $"{a}:{server.Port}")),
            Look.Text(11f), 389, 56, 460, 92, BackColor);
        var usb = Look.Label(L.T("Cavo USB", "USB cable", "USB 数据线", "USB 傳輸線", "USB ケーブル"), Look.Title(15f), 388, 150, 460, 30, BackColor);
        var usbText = Look.Label(adb.Status, Look.Text(11f), 389, 180, 460, 48, BackColor);
        wifi.Anchor = wifiText.Anchor = usb.Anchor = usbText.Anchor = right;

        var phones = new Card(392, 240, 456, 216) { Anchor = right };
        _count = Look.Label("", Look.Title(15f), 16, 16, 410, 30, Color.White);
        _phones.BackColor = Color.White;
        _phones.ForeColor = Look.Ink;
        _phones.BorderStyle = BorderStyle.None;
        _phones.DrawMode = DrawMode.OwnerDrawFixed;
        _phones.Font = Look.Text(11.5f);
        _phones.SelectionMode = SelectionMode.None;
        _phones.Bounds = new Rectangle(16, 50, 420, 150);
        _phones.Anchor = _count.Anchor = right;
        _phones.DrawItem += DrawPhone;
        phones.Controls.AddRange([_count, _phones]);

        // The log helps when something does not work: closed until asked for.
        var logCard = new Card(32, 536, 816, LogHeight - 26) { Anchor = right, Visible = false };
        _log.Multiline = true;
        _log.ReadOnly = true;
        _log.ScrollBars = ScrollBars.Vertical;
        _log.BackColor = Color.White;
        _log.ForeColor = Look.Ink;
        _log.BorderStyle = BorderStyle.None;
        _log.Font = new Font("Consolas", 10f);
        _log.Bounds = new Rectangle(14, 14, 782, LogHeight - 60);
        _log.Anchor = right | AnchorStyles.Bottom;
        _log.AccessibleName = L.T("Dettagli tecnici", "Technical details", "技术详情", "技術詳情", "技術情報");
        logCard.Controls.Add(_log);

        var show = L.T("Mostra i dettagli tecnici", "Show technical details", "显示技术详情", "顯示技術詳情", "技術情報を表示");
        var hide = L.T("Nascondi i dettagli tecnici", "Hide technical details", "隐藏技术详情", "隱藏技術詳情", "技術情報を隠す");
        var details = new PosterButton(show, false, 392, 474, 260, 42);
        Resize += (_, _) => logCard.Height = Math.Max(0, ClientSize.Height - logCard.Top - 26 * DeviceDpi / 96);
        details.Click += (_, _) =>
        {
            logCard.Visible = !logCard.Visible;
            details.Text = logCard.Visible ? hide : show;
            var room = LogHeight * DeviceDpi / 96;
            if (WindowState == FormWindowState.Normal) Height += logCard.Visible ? room : -room;
        };

        Controls.AddRange([title, qrCard, wifi, wifiText, usb, usbText, phones, details, logCard]);

        server.SessionsChanged += () => UiThread(RefreshPhones);
        adb.StatusChanged += () => UiThread(() => usbText.Text = adb.Status);
        Log.Written += line => UiThread(() => _log.AppendText(line + Environment.NewLine));
        RefreshPhones();
        Log.Write(L.T($"In ascolto sulla porta {server.Port} ({string.Join(", ", addresses)})",
                      $"Listening on port {server.Port} ({string.Join(", ", addresses)})", $"正在监听端口 {server.Port}（{string.Join(", ", addresses)}）", $"正在監聽連接埠 {server.Port}（{string.Join(", ", addresses)}）", $"ポート {server.Port} で待機中（{string.Join(", ", addresses)}）"));
    }

    protected override void OnHandleCreated(EventArgs e)
    {
        base.OnHandleCreated(e);
        Look.TitleBar(Handle, BackColor);
        _phones.ItemHeight = 50 * DeviceDpi / 96;
    }

    protected override void OnLoad(EventArgs e)
    {
        base.OnLoad(e);
        MinimumSize = Size; // after scaling
    }

    private void RefreshPhones()
    {
        _phones.Items.Clear();
        foreach (var session in _server.Sessions.OrderBy(s => s.PlayerIndex)) _phones.Items.Add(new Phone(session));
        _count.Text = _phones.Items.Count == 0
            ? L.T("In attesa del telefono", "Waiting for your phone", "正在等待手机", "正在等待手機", "スマホを待っています")
            : L.T("Telefoni collegati", "Connected phones", "已连接的手机", "已連接的手機", "接続中のスマホ");
    }

    /// <summary>A phone in the list: <see cref="ToString"/> is what screen readers say.</summary>
    private sealed class Phone(PhoneSession session)
    {
        public readonly string Number = session.PlayerIndex >= 0 ? $"{session.PlayerIndex + 1}" : "";
        private readonly string _name = session.PlayerIndex < 0
            ? L.T("Telefono", "Phone", "手机", "手機", "スマホ")
            : L.T($"Giocatore {session.PlayerIndex + 1}", $"Player {session.PlayerIndex + 1}", $"玩家 {session.PlayerIndex + 1}", $"玩家 {session.PlayerIndex + 1}", $"プレイヤー {session.PlayerIndex + 1}");
        private readonly string _way = session.IsUsb ? "USB" : $"Wi-Fi {session.Remote.Address}";
        public override string ToString() => $"{_name}, {_way}";
    }

    private void DrawPhone(object? sender, DrawItemEventArgs e)
    {
        if (e.Index < 0) return;
        var phone = (Phone)_phones.Items[e.Index];
        var g = e.Graphics;
        var scale = DeviceDpi / 96f;
        g.SmoothingMode = SmoothingMode.AntiAlias;
        g.TextRenderingHint = TextRenderingHint.AntiAliasGridFit;
        g.FillRectangle(Brushes.White, e.Bounds);
        using var pen = new Pen(Look.Ink, Look.Line * scale);
        using var yellow = new SolidBrush(Look.Yellow);
        using var ink = new SolidBrush(Look.Ink);
        using var number = Look.Title(13f);
        using var middle = new StringFormat { Alignment = StringAlignment.Center, LineAlignment = StringAlignment.Center };
        using var left = new StringFormat { LineAlignment = StringAlignment.Center };
        var disc = new RectangleF(e.Bounds.X + 4 * scale, e.Bounds.Y + 6 * scale, 36 * scale, 36 * scale);
        g.FillEllipse(yellow, disc);
        g.DrawEllipse(pen, disc);
        g.DrawString(phone.Number, number, ink, disc, middle);
        g.DrawString(phone.ToString(), _phones.Font, ink, new RectangleF(disc.Right + 12 * scale, disc.Y, e.Bounds.Width - disc.Right - 12 * scale, disc.Height), left);
    }

    private void UiThread(Action action)
    {
        if (IsDisposed) return;
        if (InvokeRequired) BeginInvoke(action);
        else action();
    }

    private static Image QrImage(string text)
    {
        using var generator = new QRCodeGenerator();
        using var data = generator.CreateQrCode(text, QRCodeGenerator.ECCLevel.M);
        var png = new PngByteQRCode(data).GetGraphic(10, drawQuietZones: false);
        return Image.FromStream(new MemoryStream(png));
    }
}
