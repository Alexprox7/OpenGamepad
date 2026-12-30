using System.Buffers.Binary;

namespace OpenGamepad.Companion;

/// <summary>
/// Wire format shared with the phone (compatible with Remote Gamepad).
/// Phone -> PC: u16 length | u8 major | u8 minor | u16 sequence | u8 type | payload
/// PC -> phone: u16 length | u8 major | u8 minor | u8 type | payload
/// All integers little-endian, except the 64-bit device id in the hello (big-endian).
/// </summary>
public static class Protocol
{
    public const byte Major = 1;
    public const byte Minor = 22;
    public const int RxHeaderSize = 7;
    public const int TxHeaderSize = 5;

    public const byte TypeHello = 0;
    public const byte TypeState = 1;
    public const byte TypeFeedback = 2;
    /// <summary>OpenGamepad extension: u8 HID modifiers, u8 count, count × u8 HID key usages.</summary>
    public const byte TypeKeyboard = 16;
    /// <summary>OpenGamepad extension: phone motion sample, see <see cref="MotionSample"/>. Only the PlayStation controller uses it.</summary>
    public const byte TypeMotion = 17;
    /// <summary>OpenGamepad extension: finger on the touchpad, see <see cref="TouchSample"/>. Only the PlayStation controller uses it.</summary>
    public const byte TypeTouch = 24;

    public const byte OsWindows = 1;
    public const byte OsLinux = 2;
    public const byte OsMac = 3;

    /// <summary>Extension block appended to hello and reply when both sides are OpenGamepad.</summary>
    public static readonly byte[] ExtensionMagic = "OGP"u8.ToArray();
    public const byte ExtensionVersion = 1;

    public static byte[] Frame(byte type, ReadOnlySpan<byte> payload)
    {
        var packet = new byte[TxHeaderSize + payload.Length];
        BinaryPrimitives.WriteUInt16LittleEndian(packet, (ushort)packet.Length);
        packet[2] = Major;
        packet[3] = Minor;
        packet[4] = type;
        payload.CopyTo(packet.AsSpan(TxHeaderSize));
        return packet;
    }

    public static bool TryParse(ReadOnlySpan<byte> packet, out PhoneMessage message)
    {
        message = default;
        if (packet.Length < RxHeaderSize) return false;
        int length = BinaryPrimitives.ReadUInt16LittleEndian(packet);
        if (length < RxHeaderSize || length > packet.Length) return false;
        message = new PhoneMessage(
            packet[2], packet[3],
            BinaryPrimitives.ReadUInt16LittleEndian(packet[4..]),
            packet[6],
            packet[RxHeaderSize..length].ToArray());
        return true;
    }
}

public readonly record struct PhoneMessage(byte Major, byte Minor, ushort Sequence, byte Type, byte[] Payload);

/// <summary>Phone motion in the controller frame: acceleration in 1/1000 g, turns in 0.1 degrees per second.</summary>
public readonly record struct MotionSample(
    uint Microseconds, short AccelX, short AccelY, short AccelZ, short GyroX, short GyroY, short GyroZ)
{
    public static bool TryDecode(ReadOnlySpan<byte> p, out MotionSample sample)
    {
        sample = default;
        if (p.Length < 16) return false;
        sample = new MotionSample(
            BinaryPrimitives.ReadUInt32LittleEndian(p),
            BinaryPrimitives.ReadInt16LittleEndian(p[4..]),
            BinaryPrimitives.ReadInt16LittleEndian(p[6..]),
            BinaryPrimitives.ReadInt16LittleEndian(p[8..]),
            BinaryPrimitives.ReadInt16LittleEndian(p[10..]),
            BinaryPrimitives.ReadInt16LittleEndian(p[12..]),
            BinaryPrimitives.ReadInt16LittleEndian(p[14..]));
        return true;
    }
}

/// <summary>One finger on a PlayStation touchpad, 1920 × 942 points, and whether the touchpad is pressed.</summary>
public readonly record struct TouchSample(bool Down, bool Click, ushort X, ushort Y)
{
    public static bool TryDecode(ReadOnlySpan<byte> p, out TouchSample sample)
    {
        sample = default;
        if (p.Length < 5) return false;
        sample = new TouchSample(
            (p[0] & 1) != 0, (p[0] & 2) != 0,
            Math.Min(BinaryPrimitives.ReadUInt16LittleEndian(p[1..]), (ushort)1919),
            Math.Min(BinaryPrimitives.ReadUInt16LittleEndian(p[3..]), (ushort)941));
        return true;
    }
}

/// <summary>Xbox 360 report: XUSB button bits, signed sticks, 0-255 triggers.</summary>
public readonly record struct ControllerState(
    ushort Buttons, short LeftX, short LeftY, short RightX, short RightY, byte LeftTrigger, byte RightTrigger)
{
    public static bool TryDecode(ReadOnlySpan<byte> p, out ControllerState state)
    {
        state = default;
        if (p.Length < 12) return false;
        state = new ControllerState(
            BinaryPrimitives.ReadUInt16LittleEndian(p),
            BinaryPrimitives.ReadInt16LittleEndian(p[2..]),
            BinaryPrimitives.ReadInt16LittleEndian(p[4..]),
            BinaryPrimitives.ReadInt16LittleEndian(p[6..]),
            BinaryPrimitives.ReadInt16LittleEndian(p[8..]),
            p[10], p[11]);
        return true;
    }
}
