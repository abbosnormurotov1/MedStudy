import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** Single-file program: java -Dout=<dir> -cp <pdfbox jars> ExtractPdfText.java <pdf>... */
public class ExtractPdfText {
    public static void main(String[] args) throws Exception {
        String out = System.getProperty("out");
        for (String path : args) {
            try (PDDocument doc = PDDocument.load(new File(path))) {
                String name = new File(path).getName().replaceAll("(?i)\\.pdf$", ".txt");
                String text = new PDFTextStripper().getText(doc);
                try (Writer w = new OutputStreamWriter(new FileOutputStream(new File(out, name)), StandardCharsets.UTF_8)) { w.write(text); }
                System.out.println(name + "  pages=" + doc.getNumberOfPages() + "  chars=" + text.length());
            }
        }
    }
}
