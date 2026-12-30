using Nefarius.ViGEm.Client;
using Nefarius.ViGEm.Client.Targets;
using Nefarius.ViGEm.Client.Targets.Xbox360;

namespace OpenGamepad.Companion;

/// <summary>Windows backend: ViGEmBus Xbox 360 and PlayStation 4 controllers, and SendInput keyboard.</summary>
public sealed class WindowsPlatform(ViGEmClient vigem) : IPlatform
{
    public byte OsCode => Protocol.OsWindows;

    public IVirtualPad CreatePad(bool playStation) =>
        playStation ? new PlayStationPad(vigem.CreateDualShock4Controller()) : new ViGEmPad(vigem.CreateXbox360Controller());

    public IKeyboardOutput CreateKeyboard() => new KeyboardInjector();
}

internal sealed class ViGEmPad : IVirtualPad
{
    private readonly IXbox360Controller _pad;

    public event Action<byte, byte, byte>? Feedback;

    public ViGEmPad(IXbox360Controller pad)
    {
        _pad = pad;
        _pad.AutoSubmitReport = false;
        _pad.FeedbackReceived += (_, e) => Feedback?.Invoke(e.LargeMotor, e.SmallMotor, e.LedNumber);
        _pad.Connect();
    }

    public void Update(ControllerState s)
    {
        _pad.SetButtonsFull(s.Buttons);
        _pad.SetAxisValue(Xbox360Axis.LeftThumbX, s.LeftX);
        _pad.SetAxisValue(Xbox360Axis.LeftThumbY, s.LeftY);
        _pad.SetAxisValue(Xbox360Axis.RightThumbX, s.RightX);
        _pad.SetAxisValue(Xbox360Axis.RightThumbY, s.RightY);
        _pad.SetSliderValue(Xbox360Slider.LeftTrigger, s.LeftTrigger);
        _pad.SetSliderValue(Xbox360Slider.RightTrigger, s.RightTrigger);
        _pad.SubmitReport();
    }

    public void Dispose() => _pad.Disconnect();
}

internal sealed class PlayStationPad : IVirtualPad
{
    private readonly IDualShock4Controller _pad;
    private readonly DualShock4Report _report = new();

    public event Action<byte, byte, byte>? Feedback;

    public bool IsPlayStation => true;

    public PlayStationPad(IDualShock4Controller pad)
    {
        _pad = pad;
        // It has a coloured light instead of a player number.
#pragma warning disable CS0618 // Its replacement has to be asked over and over; for the motors alone the event is enough.
        _pad.FeedbackReceived += (_, e) => Feedback?.Invoke(e.LargeMotor, e.SmallMotor, 255);
#pragma warning restore CS0618
        _pad.Connect();
        _pad.SubmitRawReport(_report.Bytes);
    }

    public void Update(ControllerState state)
    {
        _report.Set(state, Environment.TickCount64);
        _pad.SubmitRawReport(_report.Bytes);
    }

    public void Move(MotionSample sample)
    {
        _report.Set(sample, Environment.TickCount64);
        _pad.SubmitRawReport(_report.Bytes);
    }

    public void Touch(TouchSample sample)
    {
        _report.Set(sample);
        _pad.SubmitRawReport(_report.Bytes);
    }

    public void Dispose() => _pad.Disconnect();
}
