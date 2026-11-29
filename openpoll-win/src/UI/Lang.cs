namespace MultiPollStudio.UI
{
    internal static class Lang
    {
        internal static bool Indonesian;
        internal static string Text(string english, string indonesia) { return Indonesian ? indonesia : english; }
        internal static string Choice(string value)
        {
            switch (value) {
                case "System": return Text(value, "Sistem");
                case "White": return Text(value, "Putih");
                case "Dark": return Text(value, "Gelap");
                case "Classic": return Text(value, "Klasik");
                default: return value;
            }
        }
    }
}
