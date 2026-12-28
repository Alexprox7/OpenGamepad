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
    public void Update(ControllerState state) => Last = state;
    public void Dispose() => Gone = true;
}

sealed class FakePlatform : IPlatform
{
    public readonly List<FakePad> Pads = [];
    public bool Fail;
    public byte OsCode => 0;
    public IVirtualPad CreatePad() { if (Fail) throw new InvalidOperationException("no driver"); Pads.Add(new()); return Pads[^1]; }
    public IKeyboardOutput CreateKeyboard() => throw new NotSupportedException();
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
