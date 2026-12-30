using System.Buffers.Binary;

namespace OpenGamepad.Companion;

/// <summary>
/// Input report of a PlayStation 4 controller over USB, without its report id: what games read, gyroscope included.
/// Times are in milliseconds, from any clock that only goes forward.
/// </summary>
public sealed class DualShock4Report
{
    /// <summary>A phone that sends no motion for this long is taken as still.</summary>
    private const long MotionTimeout = 250;

    private long _movedAt;

    public byte[] Bytes { get; } = new byte[63];

    public DualShock4Report()
    {
        // Two fingers for each of the three touch packets, all lifted: a zero would be a finger in the corner.
        foreach (var finger in new[] { 34, 38, 43, 47, 52, 56 }) Bytes[finger] = 0x80;
        Bytes[29] = 0x1B; // cable in, battery full
        Write(20, 8192); // flat on the table
        Set(new ControllerState(), 0);
    }

    public void Set(ControllerState s, long now)
    {
        Bytes[0] = Stick(s.LeftX);
        Bytes[1] = Stick(-s.LeftY);
        Bytes[2] = Stick(s.RightX);
        Bytes[3] = Stick(-s.RightY);

        bool On(int xbox) => (s.Buttons & xbox) != 0;
        byte Bit(int xbox, int here) => (byte)(On(xbox) ? here : 0);
        Bytes[4] = (byte)(Direction(On(1), On(2), On(4), On(8)) | Bit(0x4000, 0x10) | Bit(0x1000, 0x20) | Bit(0x2000, 0x40) | Bit(0x8000, 0x80));
        Bytes[5] = (byte)(Bit(0x0100, 0x01) | Bit(0x0200, 0x02) | (s.LeftTrigger > 0 ? 0x04 : 0) | (s.RightTrigger > 0 ? 0x08 : 0) |
                          Bit(0x0020, 0x10) | Bit(0x0010, 0x20) | Bit(0x0040, 0x40) | Bit(0x0080, 0x80));
        Bytes[6] = (byte)(Bytes[6] & 0x02 | Bit(0x0400, 0x01)); // 2 is the touchpad's
        Bytes[7] = s.LeftTrigger;
        Bytes[8] = s.RightTrigger;

        if (now - _movedAt > MotionTimeout) Bytes.AsSpan(12, 6).Clear();
    }

    /// <summary>
    /// The phone's axes are x right, y to the top edge, z out of the screen; the controller's are x right, y out of
    /// its face, z towards the player. 16 units for each degree per second, 8192 for each g.
    /// </summary>
    public void Set(MotionSample m, long now)
    {
        _movedAt = now;
        BinaryPrimitives.WriteUInt16LittleEndian(Bytes.AsSpan(9), (ushort)((ulong)m.Microseconds * 3 / 16));
        Write(12, m.GyroX * 1.6);
        Write(14, m.GyroZ * 1.6);
        Write(16, -m.GyroY * 1.6);
        Write(18, m.AccelX * 8.192);
        Write(20, m.AccelZ * 8.192);
        Write(22, -m.AccelY * 8.192);
    }

    /// <summary>The first touch packet: a finger has a number, new at every touch, with the high bit set once it is up.</summary>
    public void Set(TouchSample t)
    {
        Bytes[6] = (byte)(Bytes[6] & ~0x02 | (t.Click ? 0x02 : 0));
        bool wasDown = (Bytes[34] & 0x80) == 0;
        if (!t.Down && !wasDown) return;
        Bytes[32] = 1;
        Bytes[33]++;
        if (t.Down && !wasDown) Bytes[34] = (byte)(Bytes[34] + 1 & 0x7F);
        if (!t.Down) { Bytes[34] |= 0x80; return; }
        Bytes[35] = (byte)t.X;
        Bytes[36] = (byte)(t.X >> 8 | (t.Y & 15) << 4);
        Bytes[37] = (byte)(t.Y >> 4);
    }

    private void Write(int at, double value) =>
        BinaryPrimitives.WriteInt16LittleEndian(Bytes.AsSpan(at), (short)Math.Clamp(Math.Round(value), short.MinValue, short.MaxValue));

    private static byte Stick(int value) => (byte)((Math.Min(value, short.MaxValue) + 32768) >> 8);

    /// <summary>0 is up, then clockwise; 8 is released.</summary>
    private static int Direction(bool up, bool down, bool left, bool right) => ((right ? 1 : 0) - (left ? 1 : 0), (up ? 1 : 0) - (down ? 1 : 0)) switch
    {
        (0, 1) => 0, (1, 1) => 1, (1, 0) => 2, (1, -1) => 3, (0, -1) => 4, (-1, -1) => 5, (-1, 0) => 6, (-1, 1) => 7, _ => 8,
    };
}
