namespace OpenGamepad.Companion;

/// <summary>
/// A phone paired over Bluetooth, on the channel it reserves for the companion (docs/PROTOCOL.md).
/// While its virtual controller exists the phone keeps the normal gamepad still, so programs do not get
/// every press twice; when this stops, the phone is a plain Bluetooth gamepad again.
/// </summary>
public sealed class BluetoothPhone(Stream channel, IPlatform platform) : IDisposable
{
    public const byte ReportId = 4;
    // The phone speaks every 500 ms and waits 1.5 s for the companion.
    private const int AnswerMs = 400;
    private const int QuietMs = 700;
    private const int AwayMs = 2000;

    private readonly CancellationTokenSource _cts = new();
    private readonly SemaphoreSlim _writing = new(1, 1);
    private readonly object _lock = new();
    private IVirtualPad? _pad;
    private long _lastReport, _lastAnswer;
    private byte _large, _small, _led = 255;

    /// <summary>The computer remembers phones that are off too: only one that speaks has a controller.</summary>
    public bool Connected { get { lock (_lock) return _pad is not null; } }
    public int PlayerIndex => _led < 16 ? _led : -1;

    public event Action? Changed;

    /// <summary>Runs until the channel closes or <see cref="Dispose"/>.</summary>
    public async Task RunAsync()
    {
        var watch = WatchAsync();
        var report = new byte[64];
        try
        {
            while (true)
            {
                int length = await channel.ReadAsync(report, _cts.Token);
                if (length == 0) break;
                if (report[0] == ReportId && ControllerState.TryDecode(report.AsSpan(1, length - 1), out var state)) Apply(state);
            }
        }
        catch (Exception e) when (e is IOException or OperationCanceledException or ObjectDisposedException)
        {
            // unpaired, or stopped
        }
        catch (Exception e) when (e is not OutOfMemoryException)
        {
            Log.Write($"Bluetooth: {e.Message}");
        }
        finally
        {
            Dispose();
            await watch;
        }
    }

    private void Apply(ControllerState state)
    {
        bool added = false, answer = false;
        lock (_lock)
        {
            if (_cts.IsCancellationRequested) return;
            var now = Environment.TickCount64;
            Interlocked.Exchange(ref _lastReport, now);
            if (_pad is null)
            {
                // First the controller, then the word to the phone: without a controller it must go on as it is.
                _pad = platform.CreatePad(playStation: false);
                _pad.Feedback += OnFeedback;
                added = true;
            }
            _pad.Update(state);
            if (added || now - _lastAnswer >= AnswerMs) (_lastAnswer, answer) = (now, true);
        }
        if (answer) _ = SendAsync(true);
        if (added) Changed?.Invoke();
    }

    private long Quiet => Environment.TickCount64 - Interlocked.Read(ref _lastReport);

    private async Task WatchAsync()
    {
        try
        {
            while (true)
            {
                await Task.Delay(250, _cts.Token);
                if (Quiet > AwayMs) RemovePad();
            }
        }
        catch (OperationCanceledException) { }
    }

    private void OnFeedback(byte large, byte small, byte led)
    {
        (_large, _small) = (large, small);
        if (led < 16) _led = led;
        _ = SendAsync(true);
        Changed?.Invoke();
    }

    private async Task SendAsync(bool here)
    {
        // Windows connects a phone again to deliver a report: one that has just left must be let go.
        if (Quiet > QuietMs) return;
        byte[] report = here ? [ReportId, 1, _large, _small, _led] : [ReportId, 0, 0, 0, 255];
        // Dispose waits for this on the window's thread.
        await _writing.WaitAsync().ConfigureAwait(false);
        try { await channel.WriteAsync(report).ConfigureAwait(false); }
        catch (Exception e) when (e is IOException or ObjectDisposedException) { }
        finally { _writing.Release(); }
    }

    private void RemovePad()
    {
        lock (_lock)
        {
            if (_pad is null) return;
            _pad.Feedback -= OnFeedback;
            try { _pad.Dispose(); } catch { /* already gone */ }
            _pad = null;
            (_large, _small, _led) = (0, 0, 255);
        }
        Changed?.Invoke();
    }

    public void Dispose()
    {
        lock (_lock)
        {
            if (_cts.IsCancellationRequested) return;
            _cts.Cancel();
        }
        bool told = Connected;
        RemovePad();
        // The phone would notice by itself, but later. It may be out of reach: do not wait for it.
        if (told) SendAsync(false).Wait(300);
        channel.Dispose();
    }
}
