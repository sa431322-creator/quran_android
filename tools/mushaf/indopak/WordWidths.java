import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.font.TextLayout;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Measures every word of .cache/words.txt in the IndoPak font (.cache/font.ttf), shaped, at
 * 100 px, and writes .cache/widths.tsv (word, advance). generate_layout.mjs uses the widths to
 * split an ayah between the printed lines it spans.
 *
 *   java tools/mushaf/indopak/WordWidths.java
 */
public class WordWidths {
  public static void main(String[] args) throws Exception {
    Path cache = Path.of("tools/mushaf/indopak/.cache");
    Font font = Font.createFont(Font.TRUETYPE_FONT, new File(cache.resolve("font.ttf").toString())).deriveFont(100f);
    FontRenderContext frc = new FontRenderContext(null, true, true);
    List<String> out = new ArrayList<>();
    for (String word : Files.readAllLines(cache.resolve("words.txt"), StandardCharsets.UTF_8)) {
      if (word.isEmpty()) continue;
      float advance = new TextLayout(word, font, frc).getAdvance();
      out.add(word + "\t" + advance);
    }
    float space = new TextLayout("\u0627 \u0627", font, frc).getAdvance() - new TextLayout("\u0627\u0627", font, frc).getAdvance();
    out.add(" \t" + space);
    Files.write(cache.resolve("widths.tsv"), out, StandardCharsets.UTF_8);
    System.out.println(out.size() + " widths, space " + space);
  }
}
