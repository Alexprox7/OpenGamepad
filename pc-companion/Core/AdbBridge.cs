using System.Diagnostics;

namespace OpenGamepad.Companion;

/// <summary>
/// USB support: for every phone authorized over ADB, maps the phone's
/// 127.0.0.1:port to this PC with "adb reverse", so the app connects over the cable.
/// </summary>
public sealed class AdbBridge : IDisposable
{
    private readonly int _port;
    private readonly HashSet<string> _reversed = [];
    private readonly CancellationTokenSource _cts = new();

    public string? AdbPath { get; } = FindAdb();
    public string Status { get; private set; } = "";
    public event Action? StatusChanged;

    public AdbBridge(int port)
    {
        _port = port;
        if (AdbPath is null)
        {
            Status = L.T("Per usare il cavo installa Android platform-tools (adb)",
                "To use the cable install Android platform-tools (adb)", "要使用数据线，请安装 Android platform-tools (adb)", "要使用傳輸線，請安裝 Android platform-tools (adb)", "ケーブルを使うには Android platform-tools (adb) をインストールしてください", "Para usar el cable instala Android platform-tools (adb)", "Pour utiliser le câble, installez Android platform-tools (adb)", "Para usar o cabo, instale o Android platform-tools (adb)");
            return;
        }
        _ = PollAsync();
    }

    private async Task PollAsync()
    {
        while (!_cts.IsCancellationRequested)
        {
            try { await RefreshAsync(); }
            catch (Exception e) { SetStatus($"ADB: {e.Message}"); }
            try { await Task.Delay(2000, _cts.Token); }
            catch (OperationCanceledException) { return; }
        }
    }

    private async Task RefreshAsync()
    {
        var output = await RunAsync("devices");
        var devices = output.Split('\n')
            .Select(l => l.Trim().Split('\t'))
            .Where(p => p.Length == 2)
            .ToList();
        var ready = devices.Where(p => p[1] == "device").Select(p => p[0]).ToList();
        _reversed.IntersectWith(ready);

        foreach (var serial in ready)
        {
            // The rule disappears when ADB or the cable reconnects: check it every time.
            var rules = await RunAsync($"-s {serial} reverse --list");
            if (rules.Contains($"tcp:{_port} tcp:{_port}")) continue;
            await RunAsync($"-s {serial} reverse tcp:{_port} tcp:{_port}");
            if (_reversed.Add(serial)) Log.Write(L.T($"USB pronto su {serial}", $"USB ready on {serial}", $"USB 已就绪：{serial}", $"USB 已就緒：{serial}", $"USB 準備完了：{serial}", $"USB listo en {serial}", $"USB prêt sur {serial}", $"USB pronto em {serial}"));
            else Log.Write(L.T($"USB ripristinato su {serial}", $"USB restored on {serial}", $"USB 已恢复：{serial}", $"USB 已恢復：{serial}", $"USB を復旧：{serial}", $"USB restablecido en {serial}", $"USB rétabli sur {serial}", $"USB restabelecido em {serial}"));
        }

        var unauthorized = devices.Count(p => p[1] == "unauthorized");
        SetStatus(ready.Count switch
        {
            0 when unauthorized > 0 => L.T("Autorizza il debug USB sul telefono", "Allow USB debugging on the phone", "请在手机上允许 USB 调试", "請在手機上允許 USB 偵錯", "スマホで USB デバッグを許可してください", "Permite la depuración USB en el teléfono", "Autorisez le débogage USB sur le téléphone", "Permita a depuração USB no telefone"),
            0 => L.T("Nessun telefono collegato", "No phone connected", "未连接手机", "未連接手機", "スマホが接続されていません", "Ningún teléfono conectado", "Aucun téléphone connecté", "Nenhum telefone conectado"),
            _ => L.T("Telefono pronto: nell'app scegli PC e USB, poi Gioca", "Phone ready: in the app choose PC and USB, then Play",
                "手机已就绪：在应用中选择 PC 和 USB，然后开始", "手機已就緒：在 App 中選擇 PC 和 USB，然後開始", "準備完了：アプリで PC と USB を選んで開始", "Teléfono listo: en la app elige PC y USB, después Jugar", "Téléphone prêt : dans l’appli, choisissez PC et USB, puis Jouer", "Telefone pronto: no app escolha PC e USB, depois Jogar"),
        });
    }

    private void SetStatus(string status)
    {
        if (status == Status) return;
        Status = status;
        StatusChanged?.Invoke();
    }

    private async Task<string> RunAsync(string arguments)
    {
        using var process = Process.Start(new ProcessStartInfo(AdbPath!, arguments)
        {
            RedirectStandardOutput = true,
            RedirectStandardError = true,
            UseShellExecute = false,
            CreateNoWindow = true,
        })!;
        var output = await process.StandardOutput.ReadToEndAsync(_cts.Token);
        await process.WaitForExitAsync(_cts.Token);
        return output;
    }

    private static string? FindAdb()
    {
        var exe = OperatingSystem.IsWindows() ? "adb.exe" : "adb";
        var candidates = new List<string>
        {
            Path.Combine(AppContext.BaseDirectory, "adb", exe),
            Path.Combine(AppContext.BaseDirectory, exe),
        };
        candidates.AddRange((Environment.GetEnvironmentVariable("PATH") ?? "")
            .Split(Path.PathSeparator, StringSplitOptions.RemoveEmptyEntries)
            .Select(dir => Path.Combine(dir.Trim(), exe)));
        foreach (var sdk in new[] { "ANDROID_HOME", "ANDROID_SDK_ROOT" }.Select(Environment.GetEnvironmentVariable))
            if (!string.IsNullOrEmpty(sdk)) candidates.Add(Path.Combine(sdk, "platform-tools", exe));
        candidates.Add(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
            "Android", "Sdk", "platform-tools", exe));
        candidates.Add(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile),
            "Android", "Sdk", "platform-tools", exe));
        if (OperatingSystem.IsWindows()) candidates.Add(@"C:\platform-tools\adb.exe");
        return candidates.FirstOrDefault(File.Exists);
    }

    public void Dispose() => _cts.Cancel();
}
