namespace OpenGamepad.Companion;

internal static class Program
{
    [STAThread]
    private static void Main()
    {
        ApplicationConfiguration.Initialize();

        var vigem = DriverForm.Find();
        if (vigem is null)
        {
            using var missing = new DriverForm();
            Application.Run(missing);
            vigem = missing.Driver;
            if (vigem is null) return;
        }

        var platform = new WindowsPlatform(vigem);
        using (vigem)
        using (var server = new CompanionServer(platform))
        using (var adb = new AdbBridge(server.Port))
        using (var bluetooth = new BluetoothBridge(platform))
        {
            Application.Run(new MainForm(server, adb, bluetooth));
        }
    }
}
