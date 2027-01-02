package com.kyozx.portalhome;

import java.util.regex.Pattern;

/** Vietnamese typed the Telex way. The whole word is worked out again from the letters pressed; one that is no Vietnamese syllable stays as pressed. */
final class Telex {
  private static final String[] TONES = {"aàáảãạ", "ăằắẳẵặ", "âầấẩẫậ", "eèéẻẽẹ", "êềếểễệ", "iìíỉĩị", "oòóỏõọ", "ôồốổỗộ", "ơờớởỡợ", "uùúủũụ", "ưừứửữự", "yỳýỷỹỵ"};
  private static final String VOWELS = "aăâeêioôơuưy";
  private static final Pattern WORD = Pattern.compile("(ngh|ng|nh|gh|gi|kh|ph|th|tr|ch|qu|[bcdđghklmnprstvx])?"
      + "(oai|oay|oao|oeo|uêu|uây|uôi|ươi|ươu|iêu|yêu|uya|uyê|uyu|ai|ao|au|ay|âu|ây|eo|êu|ia|iê|yê|iu|oa|oă|oe|oi|ôi|ơi|ua|uâ|uê|ui|uô|uơ|uy|ưa|ưi|ươ|ưu|oo|[aăâeêioôơuưy])"
      + "(ch|ng|nh|[cmnptk])?");

  static String word(String raw) {
    StringBuilder b = new StringBuilder();
    int tone = 0, toneAt = -1, markAt = -1, dAt = -1; // where in raw the last mark was pressed: pressed again, it is taken off there
    String low = raw.toLowerCase(java.util.Locale.ROOT);
    if (low.startsWith("www")) return raw; // an address typed in a search box
    for (int i = 0; i < low.length(); i++) {
      char c = low.charAt(i);
      int t = "zfsrxj".indexOf(c);
      if (t >= 0 && has(b)) {
        if (t == 0 && tone == 0) return raw;
        if (t == tone) return without(raw, toneAt);
        tone = t; toneAt = i; continue;
      }
      if (c == 'd' && b.length() > 0 && b.charAt(0) == 'd') { b.setCharAt(0, 'đ'); dAt = i; continue; }
      if (c == 'd' && b.length() > 0 && b.charAt(0) == 'đ') return without(raw, dAt);
      if (c == 'w') {
        if (!has(b)) b.append('ư'); else if (!hook(b)) { if (markAt < 0 || low.charAt(markAt) != 'w') return raw; return without(raw, markAt); }
        markAt = i; continue;
      }
      int k = "aeo".indexOf(c);
      if (k >= 0) {
        int from = vowelStart(b), at = b.lastIndexOf("" + c), other = k == 1 ? -1 : b.lastIndexOf(k == 0 ? "ă" : "ơ");
        if (at >= from) { b.setCharAt(at, "âêô".charAt(k)); markAt = i; continue; }
        if (b.lastIndexOf("" + "âêô".charAt(k)) >= from) return without(raw, markAt);
        if (other >= from) { b.setCharAt(other, k == 0 ? 'â' : 'ô'); if (other > from && b.charAt(other - 1) == 'ư') b.setCharAt(other - 1, 'u'); markAt = i; continue; }
      }
      b.append(c);
    }
    if (tone == 0 && toneAt < 0 && markAt < 0 && dAt < 0) return raw;
    int u = b.indexOf("ưo"); if (u >= 0) b.setCharAt(u + 1, 'ơ');
    // "uơ" is "ươ", but for huơ, thuở and khuơ with nothing after them.
    u = b.indexOf("uơ"); if (u > 0 && b.charAt(u - 1) != 'q' && (u + 2 < b.length() || b.charAt(u - 1) != 'h') || u == 0) b.setCharAt(u, 'ư');
    if (!WORD.matcher(b).matches()) return raw;
    if (tone > 0) { int i = place(b); for (String s : TONES) if (s.charAt(0) == b.charAt(i)) { b.setCharAt(i, s.charAt(tone)); break; } }
    if (raw.length() > 1 && raw.equals(raw.toUpperCase(java.util.Locale.ROOT))) return b.toString().toUpperCase(java.util.Locale.ROOT);
    if (Character.isUpperCase(raw.charAt(0))) b.setCharAt(0, Character.toUpperCase(b.charAt(0)));
    return b.toString();
  }

  /** The same mark pressed twice takes it off and leaves the letter itself: "ass" is "as", and the rest of the word stays plain. */
  private static String without(String raw, int at) { return at < 0 ? raw : raw.substring(0, at) + raw.substring(at + 1); }
  private static boolean has(StringBuilder b) { return b.length() > vowelStart(b); }
  private static int vowelStart(StringBuilder b) {
    int i = 0;
    while (i < b.length() && VOWELS.indexOf(b.charAt(i)) < 0) i++;
    if (i + 1 < b.length() && i == 1 && (b.charAt(0) == 'q' && b.charAt(1) == 'u' || b.charAt(0) == 'g' && b.charAt(1) == 'i' && VOWELS.indexOf(b.charAt(2 > b.length() - 1 ? b.length() - 1 : 2)) >= 0 && b.length() > 2)) i++;
    return i;
  }
  private static boolean hook(StringBuilder b) {
    int from = vowelStart(b), uo = b.indexOf("uo", from);
    if (uo >= 0) { b.setCharAt(uo + 1, 'ơ'); if (uo + 2 < b.length()) b.setCharAt(uo, 'ư'); return true; }
    int ua = b.indexOf("ua", from);
    if (ua >= 0) { b.setCharAt(ua, 'ư'); return true; }
    for (int i = b.length() - 1; i >= from; i--) { int k = "auoâ.ô".indexOf(b.charAt(i)) % 3; if (k >= 0) {
      if (k == 1 && i > from && b.charAt(i - 1) == 'u') i--; // "uu" is "ưu"
      b.setCharAt(i, "ăươ".charAt(k)); return true; } }
    return false;
  }
  private static int place(StringBuilder b) {
    int s = vowelStart(b), e = s, marked = -1;
    while (e < b.length() && VOWELS.indexOf(b.charAt(e)) >= 0) { if ("ăâêôơư".indexOf(b.charAt(e)) >= 0) marked = e; e++; }
    if (marked >= 0) return marked;
    int n = e - s;
    return n == 1 ? s : e < b.length() ? e - 1 : n == 3 ? s + 1 : s;
  }

  public static void main(String[] a) {
    String[] t = {"vieetj", "việt", "Tieengs", "Tiếng", "dduwowcj", "được", "hoaf", "hòa", "toans", "toán", "quas", "quá", "giaf", "già", "gif", "gì", "nguowif", "người", "google", "google",
        "ass", "as", "muwa", "mưa", "muaw", "mưa", "khoong", "không", "ANHR", "ẢNH", "test", "tét", "windows", "windows", "thuyr", "thủy", "khuya", "khuya", "nuwowcs", "nước", "ddi", "đi", "chowi", "chơi",
        "huou", "huou", "huouw", "hươu", "cuwus", "cứu", "nhw", "như", "tw", "tư", "w", "ư", "ww", "w", "www", "www", "W", "Ư", "nguwoif", "người", "nguowif", "người", "nguoiwf", "người", "duowcdj", "được", "vietej", "việt", "tieesng", "tiếng", "aaw", "ă", "oow", "ơ", "hocj", "học", "class", "clas",
        "classs", "class", "classses", "classes", "aaa", "aa", "thuowr", "thuở", "ddawks", "đắk", "hoawcj", "hoặc", "giuwowngf", "giường", "quoocs", "quốc", "gifn", "gìn", "asf", "à", "asz", "a", "tuow", "tươ", "yeeu", "yêu", "x", "x", "ps5", "ps5", "youtube", "youtube", "quyeenf", "quyền", "ngoaif", "ngoài"};
    int bad = 0;
    for (int i = 0; i < t.length; i += 2) if (!word(t[i]).equals(t[i + 1])) { bad++; System.out.println(t[i] + " -> " + word(t[i]) + ", want " + t[i + 1]); }
    System.out.println(bad == 0 ? "telex ok " + t.length / 2 : "telex BAD " + bad);
  }
}
