using System.Diagnostics;
using Nefarius.ViGEm.Client;
using Nefarius.ViGEm.Client.Exceptions;

namespace OpenGamepad.Companion;

/// <summary>Shown while the ViGEmBus driver is missing; closes by itself once it is installed.</summary>
internal sealed class DriverForm : Form
{
    private const string Download = "https://github.com/nefarius/ViGEmBus/releases/latest";

    private readonly System.Windows.Forms.Timer _timer = new() { Interval = 2000 };

    /// <summary>The driver, once found.</summary>
    public ViGEmClient? Driver { get; private set; }

    public DriverForm()
    {
        // Scaling waits for the controls: otherwise on a 125% screen the texts grow and the window does not.
        SuspendLayout();
        AutoScaleDimensions = new SizeF(96f, 96f);
        AutoScaleMode = AutoScaleMode.Dpi;
        Text = "OpenGamepad Companion";
        Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath);
        BackColor = Look.Coral;
        ClientSize = new Size(600, 300);
        FormBorderStyle = FormBorderStyle.FixedSingle;
        MaximizeBox = false;
        StartPosition = FormStartPosition.CenterScreen;

        var download = new PosterButton(L.T("Scarica il driver", "Download the driver", "下载驱动", "下載驅動程式", "ドライバーをダウンロード", "Descargar el driver", "Télécharger le pilote", "Baixar o driver"), true, 32, 206, 290, 62);
        download.Click += (_, _) => Process.Start(new ProcessStartInfo(Download) { UseShellExecute = true });
        Controls.AddRange([
            Look.Label(L.T("Manca un pezzo.", "One piece is missing.", "还缺一个组件。", "還缺一個元件。", "あとひとつ必要です。", "Falta una pieza.", "Il manque une pièce.", "Falta uma peça."), Look.Title(28f), 24, 24, 560, 54, BackColor),
            Look.Label(L.T(
                "ViGEmBus è il driver che crea il controller Xbox sul PC. Si installa una volta sola: scarica il file .exe e aprilo. Appena è pronto il companion parte da solo.",
                "ViGEmBus is the driver that creates the Xbox controller on the PC. You install it only once: download the .exe file and open it. The companion starts by itself when it is ready.",
                "ViGEmBus 是在电脑上创建 Xbox 控制器的驱动。只需安装一次：下载 .exe 文件并打开。安装完成后，伴侣程序会自动启动。",
                "ViGEmBus 是在電腦上建立 Xbox 控制器的驅動程式。只需安裝一次：下載 .exe 檔案並開啟。安裝完成後，伴侶程式會自動啟動。",
                "ViGEmBus は PC に Xbox コントローラーを作るドライバーです。インストールは一度だけ：.exe ファイルをダウンロードして開いてください。準備ができるとコンパニオンが自動で始まります。", "ViGEmBus es el driver que crea el mando Xbox en el PC. Se instala una sola vez: descarga el archivo .exe y ábrelo. En cuanto esté listo, el companion empieza solo.", "ViGEmBus est le pilote qui crée la manette Xbox sur le PC. Il s’installe une seule fois : téléchargez le fichier .exe et ouvrez-le. Dès qu’il est prêt, le companion démarre tout seul.", "ViGEmBus é o driver que cria o controle Xbox no PC. Ele é instalado uma única vez: baixe o arquivo .exe e abra-o. Assim que estiver pronto, o companion começa sozinho."),
                Look.Text(11.5f), 28, 88, 540, 104, BackColor),
            download,
        ]);
        ResumeLayout(true);

        _timer.Tick += (_, _) => { Driver = Find(); if (Driver is not null) Close(); };
        _timer.Start();
    }

    /// <summary>The driver, or null when it is not installed.</summary>
    public static ViGEmClient? Find()
    {
        try { return new ViGEmClient(); }
        catch (VigemBusNotFoundException) { return null; }
    }

    protected override void OnHandleCreated(EventArgs e)
    {
        base.OnHandleCreated(e);
        Look.TitleBar(Handle, BackColor);
    }

    protected override void Dispose(bool disposing)
    {
        if (disposing) _timer.Dispose();
        base.Dispose(disposing);
    }
}
