using System.Diagnostics;
using System.Drawing.Drawing2D;
using System.Drawing.Text;
using Microsoft.Win32;
using QRCoder;

namespace OpenGamepad.Companion;

public sealed class MainForm : Form
{
    private const int LogHeight = 220;
    private const string Settings = @"HKEY_CURRENT_USER\Software\OpenGamepad", BluetoothSetting = "BluetoothAsXbox";
    private const string TestPage = "https://alexprox7.github.io/opengamepad/test/";

    private readonly CompanionServer _server;
    private readonly BluetoothBridge _bluetooth;
    private readonly ListBox _phones = new();
    private readonly TextBox _log = new();
    private readonly Label _count;

    public MainForm(CompanionServer server, AdbBridge adb, BluetoothBridge bluetooth)
    {
        _server = server;
        _bluetooth = bluetooth;

        // Scaling waits for the controls: otherwise on a 125% screen the texts grow and the window does not.
        SuspendLayout();
        AutoScaleDimensions = new SizeF(96f, 96f);
        AutoScaleMode = AutoScaleMode.Dpi;
        Text = $"OpenGamepad Companion {Application.ProductVersion.Split('+')[0]}";
        Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath);
        BackColor = Look.Sky;
        ClientSize = new Size(940, 634);
        StartPosition = FormStartPosition.CenterScreen;

        var addresses = CompanionServer.LocalAddresses();
        var right = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right;

        // Left: the code to frame with the phone, on white because cameras need a quiet zone.
        var title = Look.Label(L.T("Collega il telefono.", "Connect your phone.", "连接手机", "連接手機", "スマホを接続", "Conecta el teléfono.", "Connectez le téléphone.", "Conecte o telefone."), Look.Title(28f), 24, 22, 350, 110, BackColor);
        var qrCard = new Card(32, 138, 318, 318);
        qrCard.Controls.Add(new PictureBox
        {
            Image = QrImage($"opengamepad://connect?c={string.Join("_", addresses)}_{server.Port}"),
            SizeMode = PictureBoxSizeMode.Zoom,
            Bounds = new Rectangle(17, 17, 278, 278),
            BackColor = Color.White,
            AccessibleName = L.T("Codice QR", "QR code", "二维码", "QR 碼", "QRコード", "Código QR", "Code QR", "Código QR"),
        });

        // Right: the other ways, then the phones.
        var wifi = Look.Label("Wi-Fi", Look.Title(15f), 388, 30, 520, 30, BackColor);
        var wifiText = Look.Label(
            L.T("Nell'app scegli PC e Wi-Fi, poi «Codice QR» o «Cerca in rete».\nA mano: ", "In the app choose PC and Wi-Fi, then “QR code” or “Search the network”.\nBy hand: ",
                "在应用中选择 PC 和 Wi-Fi，然后点“二维码”或“搜索网络”。\n手动输入：", "在 App 中選擇 PC 和 Wi-Fi，然後點「QR 碼」或「搜尋網路」。\n手動輸入：", "アプリで PC と Wi-Fi を選び、「QRコード」か「ネットワークを検索」をタップ。\n手入力：", "En la app elige PC y Wi-Fi, después «Código QR» o «Buscar en la red».\nA mano: ", "Dans l’appli, choisissez PC et Wi-Fi, puis « Code QR » ou « Rechercher sur le réseau ».\nÀ la main : ", "No app escolha PC e Wi-Fi, depois “Código QR” ou “Procurar na rede”.\nÀ mão: ") +
            string.Join("   ", addresses.Select(a => $"{a}:{server.Port}")),
            Look.Text(11f), 389, 60, 520, 88, BackColor);
        var usb = Look.Label(L.T("Cavo USB", "USB cable", "USB 数据线", "USB 傳輸線", "USB ケーブル", "Cable USB", "Câble USB", "Cabo USB"), Look.Title(15f), 388, 150, 520, 30, BackColor);
        var usbText = Look.Label(adb.Status, Look.Text(11f), 389, 180, 520, 48, BackColor);
        wifi.Anchor = wifiText.Anchor = usb.Anchor = usbText.Anchor = right;

        var bt = Look.Label("Bluetooth", Look.Title(15f), 388, 230, 520, 30, BackColor);
        var btText = Look.Label(
            L.T("Funziona anche senza companion. Se il telefono non appare qui sotto, abbinalo di nuovo.",
                "It also works without the companion. If the phone does not appear below, pair it again.",
                "没有伴侣程序也能使用。如果手机未显示在下方，请重新配对。",
                "沒有伴侶程式也能使用。如果手機未顯示在下方，請重新配對。",
                "コンパニオンなしでも使えます。スマホが下に表示されない場合は、もう一度ペアリングしてください。", "También funciona sin el companion. Si el teléfono no aparece abajo, vincúlalo de nuevo.", "Fonctionne aussi sans le companion. Si le téléphone n’apparaît pas ci-dessous, associez-le de nouveau.", "Também funciona sem o companion. Se o telefone não aparecer abaixo, pareie de novo."),
            Look.Text(11f), 389, 260, 520, 42, BackColor);
        var asXbox = new CheckBox
        {
            Text = L.T("Mostralo ai giochi come controller Xbox (sperimentale)", "Show it to games as an Xbox controller (experimental)", "以 Xbox 控制器的形式呈现给游戏（实验性）", "以 Xbox 控制器的形式呈現給遊戲（實驗性）", "ゲームには Xbox コントローラーとして見せる（試験的）", "Mostrarlo a los juegos como mando Xbox (experimental)", "Le présenter aux jeux comme manette Xbox (expérimental)", "Mostrar aos jogos como controle Xbox (experimental)"),
            Font = Look.Text(11f), ForeColor = Look.Ink, UseCompatibleTextRendering = true, Cursor = Cursors.Hand,
            Bounds = new Rectangle(392, 306, 516, 28),
            Checked = Registry.GetValue(Settings, BluetoothSetting, 1) is not 0,
        };
        asXbox.CheckedChanged += (_, _) =>
        {
            Registry.SetValue(Settings, BluetoothSetting, asXbox.Checked ? 1 : 0);
            bluetooth.Enabled = asXbox.Checked;
        };
        bt.Anchor = btText.Anchor = asXbox.Anchor = right;

        var phones = new Card(392, 344, 516, 212) { Anchor = right };
        _count = Look.Label("", Look.Title(15f), 16, 16, 470, 30, Color.White);
        _phones.BackColor = Color.White;
        _phones.ForeColor = Look.Ink;
        _phones.BorderStyle = BorderStyle.None;
        _phones.DrawMode = DrawMode.OwnerDrawFixed;
        _phones.Font = Look.Text(11.5f);
        _phones.SelectionMode = SelectionMode.None;
        _phones.Bounds = new Rectangle(16, 50, 480, 150);
        _phones.Anchor = _count.Anchor = right;
        _phones.DrawItem += DrawPhone;
        phones.Controls.AddRange([_count, _phones]);

        // The log helps when something does not work: closed until asked for.
        var logCard = new Card(32, 634, 876, LogHeight - 26) { Anchor = right, Visible = false };
        _log.Multiline = true;
        _log.ReadOnly = true;
        _log.ScrollBars = ScrollBars.Vertical;
        _log.BackColor = Color.White;
        _log.ForeColor = Look.Ink;
        _log.BorderStyle = BorderStyle.None;
        _log.Font = new Font("Consolas", 10f);
        _log.Bounds = new Rectangle(14, 14, 842, LogHeight - 60);
        _log.Anchor = right | AnchorStyles.Bottom;
        _log.AccessibleName = L.T("Dettagli tecnici", "Technical details", "技术详情", "技術詳情", "技術情報", "Detalles técnicos", "Détails techniques", "Detalhes técnicos");
        logCard.Controls.Add(_log);

        var show = L.T("Mostra i dettagli tecnici", "Show technical details", "显示技术详情", "顯示技術詳情", "技術情報を表示", "Mostrar los detalles técnicos", "Afficher les détails techniques", "Mostrar os detalhes técnicos");
        var hide = L.T("Nascondi i dettagli tecnici", "Hide technical details", "隐藏技术详情", "隱藏技術詳情", "技術情報を隠す", "Ocultar los detalles técnicos", "Masquer les détails techniques", "Ocultar os detalhes técnicos");
        var details = new PosterButton(show, false, 392, 572, 290, 42);
        var test = new PosterButton(L.T("Prova il controller", "Test the controller", "测试控制器", "測試控制器", "コントローラーをテスト", "Probar el mando", "Tester la manette", "Testar o controle"), false, 696, 572, 212, 42);
        test.Click += (_, _) => Process.Start(new ProcessStartInfo(TestPage) { UseShellExecute = true });
        Resize += (_, _) => logCard.Height = Math.Max(0, ClientSize.Height - logCard.Top - 26 * DeviceDpi / 96);
        details.Click += (_, _) =>
        {
            logCard.Visible = !logCard.Visible;
            details.Text = logCard.Visible ? hide : show;
            var room = LogHeight * DeviceDpi / 96;
            if (WindowState == FormWindowState.Normal) Height += logCard.Visible ? room : -room;
        };

        Controls.AddRange([title, qrCard, wifi, wifiText, usb, usbText, bt, btText, asXbox, phones, details, test, logCard]);
        ResumeLayout(true);

        server.SessionsChanged += () => UiThread(RefreshPhones);
        bluetooth.Changed += () => UiThread(RefreshPhones);
        bluetooth.Enabled = asXbox.Checked;
        adb.StatusChanged += () => UiThread(() => usbText.Text = adb.Status);
        Log.Written += line => UiThread(() => _log.AppendText(line + Environment.NewLine));
        RefreshPhones();
        Log.Write(L.T($"In ascolto sulla porta {server.Port} ({string.Join(", ", addresses)})",
                      $"Listening on port {server.Port} ({string.Join(", ", addresses)})", $"正在监听端口 {server.Port}（{string.Join(", ", addresses)}）", $"正在監聽連接埠 {server.Port}（{string.Join(", ", addresses)}）", $"ポート {server.Port} で待機中（{string.Join(", ", addresses)}）", $"Escuchando en el puerto {server.Port} ({string.Join(", ", addresses)})", $"À l’écoute sur le port {server.Port} ({string.Join(", ", addresses)})", $"Escutando na porta {server.Port} ({string.Join(", ", addresses)})"));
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
        var phones = _server.Sessions.Select(s => new Phone(s.PlayerIndex, (s.IsUsb ? "USB" : $"Wi-Fi {s.Remote.Address}") + (s.IsPlayStation ? ", PlayStation" : "")))
            .Concat(_bluetooth.Phones.Select(p => new Phone(p.PlayerIndex, "Bluetooth")));
        foreach (var phone in phones.OrderBy(p => p.Index)) _phones.Items.Add(phone);
        _count.Text = _phones.Items.Count == 0
            ? L.T("In attesa del telefono", "Waiting for your phone", "正在等待手机", "正在等待手機", "スマホを待っています", "Esperando el teléfono", "En attente du téléphone", "Aguardando o telefone")
            : L.T("Telefoni collegati", "Connected phones", "已连接的手机", "已連接的手機", "接続中のスマホ", "Teléfonos conectados", "Téléphones connectés", "Telefones conectados");
    }

    /// <summary>A phone in the list: <see cref="ToString"/> is what screen readers say.</summary>
    private sealed class Phone(int index, string way)
    {
        public readonly int Index = index;
        public readonly string Number = index >= 0 ? $"{index + 1}" : "";
        private readonly string _name = index < 0
            ? L.T("Telefono", "Phone", "手机", "手機", "スマホ", "Teléfono", "Téléphone", "Telefone")
            : L.T($"Giocatore {index + 1}", $"Player {index + 1}", $"玩家 {index + 1}", $"玩家 {index + 1}", $"プレイヤー {index + 1}", $"Jugador {index + 1}", $"Joueur {index + 1}", $"Jogador {index + 1}");
        public override string ToString() => $"{_name}, {way}";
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
