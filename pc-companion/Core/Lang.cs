using System.Globalization;

namespace OpenGamepad.Companion;

/// <summary>
/// Messages in the system language: Italian, English, Spanish, French, Portuguese, Chinese
/// (simplified and traditional) or Japanese; English for every other language.
/// </summary>
public static class L
{
    private static readonly int Index = Pick(SystemLanguage());

    public static string T(string italian, string english, string chineseSimplified, string chineseTraditional, string japanese,
        string spanish, string french, string portuguese) =>
        Index switch
        {
            0 => italian,
            2 => chineseSimplified,
            3 => chineseTraditional,
            4 => japanese,
            5 => spanish,
            6 => french,
            7 => portuguese,
            _ => english,
        };

    /// <summary>Such as "it-IT". The Linux build carries no culture data, so there it is read from the environment.</summary>
    private static string SystemLanguage()
    {
        var name = CultureInfo.CurrentUICulture.Name;
        if (name.Length == 0)
            name = new[] { "LC_ALL", "LC_MESSAGES", "LANG" }.Select(Environment.GetEnvironmentVariable).FirstOrDefault(v => !string.IsNullOrEmpty(v)) ?? "";
        return name.Split('.', '@')[0].Replace('_', '-');
    }

    public static int Pick(string name)
    {
        switch (name.Split('-')[0])
        {
            case "it": return 0;
            case "ja": return 4;
            case "es": return 5;
            case "fr": return 6;
            case "pt": return 7;
            case "zh":
                // zh-TW, zh-HK, zh-MO and zh-Hant-* use traditional characters.
                return name.Contains("Hant") || name.EndsWith("TW") || name.EndsWith("HK") || name.EndsWith("MO") ? 3 : 2;
            default: return 1;
        }
    }
}
