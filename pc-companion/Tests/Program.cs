// "dotnet run" here: a phone made of two queues talks to BluetoothPhone. Fails with an exception.
using System.Threading.Channels;
using OpenGamepad.Companion;

static byte[] Report(ushort buttons, byte rightTrigger = 0) =>
    [BluetoothPhone.ReportId, (byte)buttons, (byte)(buttons >> 8), 0x10, 0x27, 0, 0, 0, 0, 0, 0, 0, rightTrigger];
static void Check(bool ok, string what) { if (!ok) throw new Exception("FAILED: " + what); Console.WriteLine("ok  " + what); }
static async Task<bool> Until(Func<bool> done, int ms = 4000) { for (int i = 0; i < ms / 10 && !done(); i++) await Task.Delay(10); return done(); }

var platform = new FakePlatform();
var phone = new FakePhone();
var bridge = new BluetoothPhone(phone, platform);
var running = bridge.RunAsync();

await Task.Delay(700);
Check(platform.Pads.Count == 0 && phone.Sent.Count == 0 && !bridge.Connected, "a phone that is paired but off gets no controller and no word");

phone.Say([1, 0xFF, 0xFF, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0]);
phone.Say([BluetoothPhone.ReportId, 1, 2]);
await Task.Delay(100);
Check(platform.Pads.Count == 0, "other reports and short ones are ignored");

phone.Say(Report(0x1000, 200));
Check(await Until(() => bridge.Connected && platform.Pads[0].Last.Buttons == 0x1000), "the first report makes the controller");
Check(platform.Pads[0].Last is { LeftX: 10000, RightTrigger: 200 }, "stick and trigger arrive");
Check(await Until(() => phone.Sent.Any(r => r.SequenceEqual(new byte[] { 4, 1, 0, 0, 255 }))), "the phone is told");

platform.Pads[0].Say(210, 30, 1);
Check(await Until(() => phone.Sent.Any(r => r.SequenceEqual(new byte[] { 4, 1, 210, 30, 1 }))) && bridge.PlayerIndex == 1, "vibration and player go to the phone");

for (int i = 0; i < 4; i++) { await Task.Delay(500); phone.Say(Report(0)); }
await Task.Delay(100);
int told = phone.Sent.Count;
Check(told is >= 5 and <= 8, "while the phone speaks it hears that the companion is there");
await Task.Delay(1000);
platform.Pads[0].Say(99, 99, 1);
Check(phone.Sent.Count == told && bridge.Connected, "a phone that went quiet is not written to: Windows would call it back");

Check(await Until(() => !bridge.Connected) && platform.Pads[0].Gone && bridge.PlayerIndex == -1, "a phone that goes quiet loses its controller");
phone.Say(Report(0x2000));
Check(await Until(() => bridge.Connected) && platform.Pads.Count == 2, "and gets a new one when it is back");

bridge.Dispose();
Check(phone.Sent.Last().SequenceEqual(new byte[] { 4, 0, 0, 0, 255 }) && platform.Pads[1].Gone, "closing says goodbye");
await running.WaitAsync(TimeSpan.FromSeconds(2));

platform.Fail = true;
phone = new FakePhone();
running = new BluetoothPhone(phone, platform).RunAsync();
phone.Say(Report(0));
await running.WaitAsync(TimeSpan.FromSeconds(2));
Check(phone.Sent.Count == 0, "without a controller the phone is never told to stay still");

// The PlayStation controller: the report a game reads, 63 bytes.
var ds4 = new DualShock4Report();
Check(ds4.Bytes is { Length: 63 } b && b[0] == 128 && b[3] == 128 && b[4] == 8, "at rest the sticks are in the middle and the d-pad is free");
Check(new[] { 34, 38, 43, 47, 52, 56 }.All(i => ds4.Bytes[i] == 0x80), "no finger rests on the touchpad");
ds4.Set(new ControllerState(0x1000 | 0x0001 | 0x0008 | 0x0400, 32767, 32767, -32768, -32768, 200, 0), 0);
Check(ds4.Bytes[0] == 255 && ds4.Bytes[1] == 0 && ds4.Bytes[2] == 0 && ds4.Bytes[3] == 255, "sticks go from 0 to 255, up is 0");
Check(ds4.Bytes[4] == (0x20 | 1) && ds4.Bytes[5] == 0x04 && (ds4.Bytes[6] & 3) == 1 && ds4.Bytes[7] == 200, "A is cross, up and right one direction, LT also a button, Guide is PS");
ds4.Set(new ControllerState(0x2000 | 0x4000 | 0x8000 | 0x0100 | 0x0010 | 0x0020 | 0x0080, 0, 0, 0, 0, 0, 0), 0);
Check(ds4.Bytes[4] == (0x40 | 0x10 | 0x80 | 8) && ds4.Bytes[5] == (0x01 | 0x20 | 0x10 | 0x80), "circle, square, triangle, L1, options, share, R3");
Check(MotionSample.TryDecode([0x40, 0x0D, 3, 0, 100, 0, 0xC8, 0, 0xE8, 3, 10, 0, 20, 0, 30, 0], out var turned) && !MotionSample.TryDecode(new byte[15], out _), "a motion message is read, a short one is not");
ds4.Set(turned, 1000);
short At(int i) => BitConverter.ToInt16(ds4.Bytes, i);
Check(At(12) == 16 && At(14) == 48 && At(16) == -32, "turns: x, then z, then y backwards, 16 for each degree per second");
Check(At(18) == 819 && At(20) == 8192 && At(22) == -1638, "flat on the table gravity is on y, 8192 for each g");
Check(BitConverter.ToUInt16(ds4.Bytes, 9) == 200000 * 3 / 16, "the clock counts 5.33 microseconds");
ds4.Set(new ControllerState(), 1100);
Check(At(12) == 16, "a press does not stop the motion");
ds4.Set(new ControllerState(), 1400);
Check(At(12) == 0 && At(14) == 0 && At(16) == 0 && At(20) == 8192, "a phone that went quiet does not keep turning the camera");

// The touchpad: one finger, and the press.
Check(TouchSample.TryDecode([3, 0x7F, 0x07, 0xAD, 0x03], out var finger) && finger is { Down: true, Click: true, X: 1919, Y: 941 } && !TouchSample.TryDecode(new byte[4], out _), "a touch message is read, a short one is not");
Check(TouchSample.TryDecode([1, 0xFF, 0xFF, 0xFF, 0xFF], out var outside) && outside is { X: 1919, Y: 941 }, "a finger never leaves the touchpad");
ds4.Set(finger);
Check(ds4.Bytes[32] == 1 && (ds4.Bytes[34] & 0x80) == 0 && ds4.Bytes[35] == 0x7F && ds4.Bytes[36] == 0xD7 && ds4.Bytes[37] == 0x3A && ds4.Bytes[38] == 0x80, "one finger, twelve bits for each side");
int touchId = ds4.Bytes[34], clock = ds4.Bytes[33];
ds4.Set(new ControllerState(0x0400, 0, 0, 0, 0, 0, 0), 1500);
Check((ds4.Bytes[6] & 3) == 3, "the press of the touchpad survives the buttons");
ds4.Set(finger with { X = 5, Click = false });
Check(ds4.Bytes[34] == touchId && ds4.Bytes[33] != clock && (ds4.Bytes[6] & 3) == 1, "the same finger keeps its number while it moves");
ds4.Set(new TouchSample());
Check(ds4.Bytes[34] == (touchId | 0x80), "lifted");
ds4.Set(finger);
Check(ds4.Bytes[34] == touchId + 1, "the next touch is another finger");

// A phone over the network asks for the controller it wants.
async Task<(byte[] Reply, FakePlatform Seen)> Hello(byte[] payload)
{
    var seen = new FakePlatform();
    using var server = new CompanionServer(seen);
    using var tcp = new System.Net.Sockets.TcpClient("127.0.0.1", server.Port);
    var s = tcp.GetStream();
    byte[] packet = [(byte)(7 + payload.Length), 0, 1, 9, 0, 0, 0, .. payload];
    await s.WriteAsync(packet);
    var reply = new byte[64];
    int n = await s.ReadAsync(reply).AsTask().WaitAsync(TimeSpan.FromSeconds(3));
    if (payload.Length > 12)
    {
        byte[] motion = [23, 0, 1, 9, 1, 0, 17, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 5, 0, 0, 0, 0, 0];
        await s.WriteAsync(motion);
        await s.WriteAsync(new byte[] { 12, 0, 1, 9, 2, 0, 24, 1, 7, 0, 9, 0 });
        await Until(() => seen.Pads[0].Moved.GyroX != 0);
    }
    return (reply[..n], seen);
}
byte[] id = [1, 2, 3, 4, 5, 6, 7, 8];
// The console closes its lid without a goodbye, then calls again: one player, not two.
{
    var twice = new FakePlatform();
    using var one = new CompanionServer(twice);
    async Task<System.Net.Sockets.TcpClient> Call(byte who)
    {
        var tcp = new System.Net.Sockets.TcpClient("127.0.0.1", one.Port);
        await tcp.GetStream().WriteAsync(new byte[] { 19, 0, 1, 9, 0, 0, 0, 1, 2, 3, 4, 5, 6, 7, who, (byte)'O', (byte)'G', (byte)'P', 1 });
        return tcp;
    }
    using var asleep = await Call(8);
    await Until(() => twice.Pads.Count == 1);
    using var other = await Call(9);
    await Until(() => twice.Pads.Count == 2);
    using var back = await Call(8);
    Check(await Until(() => twice.Pads.Count == 3 && one.Sessions.Count == 2) && twice.Pads[0].Gone && !twice.Pads[1].Gone && !twice.Pads[2].Gone,
        "a device that comes back takes its own place, the others stay");
}

var (old, xbox) = await Hello([.. id, .. "OGP"u8, 1]);
Check(!xbox.PlayStation && old[^1] == 0, "a phone that asks nothing gets the Xbox controller");
var (answer, sony) = await Hello([.. id, .. "OGP"u8, 1, 1]);
Check(sony.PlayStation && answer[^1] == 1, "a phone can ask for the PlayStation one, and is told it got it");
Check(sony.Pads[0].Moved.GyroX == 5, "and its motion arrives, over the cable too");
Check(await Until(() => sony.Pads[0].Touched is { Down: true, X: 7, Y: 9 }), "and its touchpad");

// The adb inside the Windows companion is put where it can run.
var place = Path.Combine(Path.GetTempPath(), "ogp-test-" + Guid.NewGuid());
try
{
    Stream? Inside(string name) => name is "adb/adb.exe" or "adb/AdbWinApi.dll" or "adb/AdbWinUsbApi.dll" or "adb/NOTICE.txt" ? new MemoryStream("content of "u8.ToArray()) : null;
    Directory.CreateDirectory(Path.Combine(place, "1.0"));
    var adb = AdbBridge.Unpack(Inside, place, "2.0");
    Check(adb == Path.Combine(place, "2.0", "adb.exe") && Directory.GetFiles(Path.Combine(place, "2.0")).Length == 4, "adb comes out with its libraries and its licence");
    Check(!Directory.Exists(Path.Combine(place, "1.0")), "the one of an older companion goes away");
    File.WriteAllText(adb!, "cut");
    using (File.OpenRead(Path.Combine(place, "2.0", "AdbWinApi.dll"))) AdbBridge.Unpack(Inside, place, "2.0");
    Check(new FileInfo(adb!).Length == 11, "a broken file is written again, the good ones are left alone even while in use");
    Check(AdbBridge.Unpack(_ => null, place, "3.0") is null && !Directory.Exists(Path.Combine(place, "3.0")), "a companion without it writes nothing");
}
finally { Directory.Delete(place, true); }

// The system language chooses the texts; the Linux names come with an encoding.
Check(L.Pick("pt-BR") == 7 && L.Pick("es-419") == 5 && L.Pick("fr") == 6 && L.Pick("it-IT") == 0, "Spanish, French, Portuguese and Italian are chosen");
Check(L.Pick("zh-TW") == 3 && L.Pick("zh-Hant-HK") == 3 && L.Pick("zh-CN") == 2, "both kinds of Chinese are told apart");
Check(L.Pick("de-DE") == 1 && L.Pick("C") == 1 && L.Pick("") == 1, "every other language falls back to English");

sealed class FakePad : IVirtualPad
{
    public ControllerState Last;
    public bool Gone;
    public event Action<byte, byte, byte>? Feedback;
    public void Say(byte large, byte small, byte led) => Feedback?.Invoke(large, small, led);
    public MotionSample Moved;
    public TouchSample Touched;
    public bool IsPlayStation { get; init; }
    public void Update(ControllerState state) => Last = state;
    public void Move(MotionSample sample) => Moved = sample;
    public void Touch(TouchSample sample) => Touched = sample;
    public void Dispose() => Gone = true;
}

sealed class FakePlatform : IPlatform
{
    public readonly List<FakePad> Pads = [];
    public bool Fail;
    public byte OsCode => 0;
    public bool PlayStation;
    public IVirtualPad CreatePad(bool playStation) { if (Fail) throw new InvalidOperationException("no driver"); PlayStation = playStation; Pads.Add(new() { IsPlayStation = playStation }); return Pads[^1]; }
    public IKeyboardOutput CreateKeyboard() => new NoKeys();
}

sealed class NoKeys : IKeyboardOutput
{
    public void Apply(ReadOnlySpan<byte> payload) { }
    public void ReleaseAll() { }
}

sealed class FakePhone : Stream
{
    private readonly Channel<byte[]> _in = Channel.CreateUnbounded<byte[]>();
    public readonly List<byte[]> Sent = [];
    public void Say(byte[] report) => _in.Writer.TryWrite(report);
    public override async ValueTask<int> ReadAsync(Memory<byte> b, CancellationToken t = default) { var r = await _in.Reader.ReadAsync(t); r.CopyTo(b); return r.Length; }
    public override ValueTask WriteAsync(ReadOnlyMemory<byte> b, CancellationToken t = default) { Sent.Add(b.ToArray()); return default; }
    public override bool CanRead => true;
    public override bool CanSeek => false;
    public override bool CanWrite => true;
    public override long Length => throw new NotSupportedException();
    public override long Position { get => throw new NotSupportedException(); set => throw new NotSupportedException(); }
    public override void Flush() { }
    public override int Read(byte[] b, int o, int c) => throw new NotSupportedException();
    public override long Seek(long o, SeekOrigin s) => throw new NotSupportedException();
    public override void SetLength(long v) => throw new NotSupportedException();
    public override void Write(byte[] b, int o, int c) => throw new NotSupportedException();
}
