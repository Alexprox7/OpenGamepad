using System.Collections.Concurrent;
using System.Runtime.InteropServices;
using System.Text;
using Microsoft.Win32.SafeHandles;

namespace OpenGamepad.Companion;

/// <summary>Finds the phones paired over Bluetooth and gives each one a virtual controller.</summary>
public sealed class BluetoothBridge(IPlatform platform) : IDisposable
{
    private const string BluetoothHid = "{00001124-0000-1000-8000-00805f9b34fb}";

    private readonly ConcurrentDictionary<string, BluetoothPhone> _phones = new();
    private CancellationTokenSource? _cts;

    public event Action? Changed;
    public IReadOnlyCollection<BluetoothPhone> Phones => _phones.Values.Where(p => p.Connected).ToList();

    /// <summary>Off: the phone is a plain Bluetooth gamepad even while the companion is open.</summary>
    public bool Enabled
    {
        get => _cts is not null;
        set
        {
            if (value == Enabled) return;
            if (value)
            {
                var token = (_cts = new()).Token;
                _ = Task.Run(() => LookAsync(token));
            }
            else
            {
                _cts!.Cancel();
                _cts = null;
                foreach (var phone in _phones.Values) phone.Dispose();
            }
        }
    }

    private async Task LookAsync(CancellationToken token)
    {
        // Two companions open would make two controllers of one phone: the second waits for its turn.
        Mutex? turn = null;
        while (!token.IsCancellationRequested)
        {
            if (turn is null)
            {
                turn = new Mutex(false, "OpenGamepadBluetooth", out bool mine);
                if (!mine) { turn.Dispose(); turn = null; }
            }
            if (turn is not null) foreach (var path in Hid.Paths().Where(p => p.Contains(BluetoothHid, StringComparison.OrdinalIgnoreCase) && !_phones.ContainsKey(p)))
                if (Hid.OpenPhone(path) is { } channel) Start(path, channel, token);
            try { await Task.Delay(2000, token); }
            catch (OperationCanceledException) { break; }
        }
        turn?.Dispose();
    }

    private void Start(string path, Stream channel, CancellationToken token)
    {
        var phone = new BluetoothPhone(channel, platform);
        _phones[path] = phone;
        phone.Changed += () => Changed?.Invoke();
        _ = phone.RunAsync().ContinueWith(_ => { _phones.TryRemove(path, out var _); Changed?.Invoke(); });
        if (token.IsCancellationRequested) phone.Dispose(); // turned off meanwhile
    }

    public void Dispose() => Enabled = false;

    private static class Hid
    {
        [DllImport("hid.dll")] private static extern void HidD_GetHidGuid(out Guid guid);
        [DllImport("hid.dll")] private static extern bool HidD_GetProductString(SafeFileHandle device, byte[] text, int length);
        [DllImport("hid.dll")] private static extern bool HidD_GetPreparsedData(SafeFileHandle device, out IntPtr data);
        [DllImport("hid.dll")] private static extern bool HidD_FreePreparsedData(IntPtr data);
        [DllImport("hid.dll")] private static extern int HidP_GetCaps(IntPtr data, ushort[] caps);
        [DllImport("cfgmgr32.dll", CharSet = CharSet.Unicode)] private static extern int CM_Get_Device_Interface_List_SizeW(out int length, ref Guid kind, string? device, int flags);
        [DllImport("cfgmgr32.dll", CharSet = CharSet.Unicode)] private static extern int CM_Get_Device_Interface_ListW(ref Guid kind, string? device, char[] list, int length, int flags);
        [DllImport("kernel32.dll", CharSet = CharSet.Unicode)] private static extern SafeFileHandle CreateFileW(string path, uint access, uint share, IntPtr security, uint mode, uint flags, IntPtr template);

        private const uint ReadWrite = 0xC0000000, ShareAll = 3, Existing = 3, Overlapped = 0x40000000;

        public static string[] Paths()
        {
            HidD_GetHidGuid(out var hid);
            if (CM_Get_Device_Interface_List_SizeW(out var length, ref hid, null, 0) != 0) return [];
            var list = new char[length];
            return CM_Get_Device_Interface_ListW(ref hid, null, list, length, 0) != 0 ? [] : new string(list).Split('\0', StringSplitOptions.RemoveEmptyEntries);
        }

        /// <summary>The channel the phone reserves for the companion, or null when this is something else.</summary>
        public static Stream? OpenPhone(string path)
        {
            using (var look = CreateFileW(path, 0, ShareAll, 0, Existing, 0, 0))
            {
                var name = new byte[254];
                if (look.IsInvalid || !HidD_GetProductString(look, name, name.Length) || Encoding.Unicode.GetString(name).Split('\0')[0] != "OpenGamepad") return null;
                if (!HidD_GetPreparsedData(look, out var data)) return null;
                var caps = new ushort[32]; // HIDP_CAPS: usage, usage page, lengths…
                HidP_GetCaps(data, caps);
                HidD_FreePreparsedData(data);
                if (caps[1] != 0xFF00 || caps[0] != 1) return null;
            }
            var channel = CreateFileW(path, ReadWrite, ShareAll, 0, Existing, Overlapped, 0);
            if (!channel.IsInvalid) return new FileStream(channel, FileAccess.ReadWrite, 1, true);
            channel.Dispose();
            return null;
        }
    }
}
