package br.fakiani.chsfotos;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Gerador mínimo de .xlsx (Office Open XML), sem bibliotecas externas. */
final class Xlsx {

    // estilos: 0 normal, 1 cabeçalho, 2 porcentagem, 3 moeda, 4 número, 5 título, 6 texto quebrado
    static final int NORMAL = 0, CABECALHO = 1, PCT = 2, MOEDA = 3, NUM = 4, TITULO = 5, QUEBRA = 6;

    static final class Cel {
        final Object v;
        final int estilo;
        Cel(Object v, int estilo) { this.v = v; this.estilo = estilo; }
    }

    static Cel c(Object v, int estilo) { return new Cel(v, estilo); }

    private static final class Aba {
        String nome;
        final List<List<Cel>> linhas = new ArrayList<>();
        double[] larguras;
        int congelarLinhas;
        int linhaFiltro = -1, colsFiltro;
    }

    private final List<Aba> abas = new ArrayList<>();
    private Aba atual;

    Xlsx aba(String nome, double... larguras) {
        atual = new Aba();
        atual.nome = nome.length() > 31 ? nome.substring(0, 31) : nome;
        atual.larguras = larguras;
        abas.add(atual);
        return this;
    }

    /** Congela as linhas acima de n (cabeçalho fixo) e coloca filtro na linha n (1-based) com cols colunas. */
    Xlsx cabecalhoNaLinha(int n, int cols) {
        atual.congelarLinhas = n;
        atual.linhaFiltro = n;
        atual.colsFiltro = cols;
        return this;
    }

    Xlsx linha(Cel... cels) {
        List<Cel> l = new ArrayList<>();
        for (Cel x : cels) l.add(x);
        atual.linhas.add(l);
        return this;
    }

    Xlsx linha(List<Cel> cels) { atual.linhas.add(cels); return this; }

    int linhas() { return atual.linhas.size(); }

    void gravar(OutputStream os) throws IOException {
        ZipOutputStream z = new ZipOutputStream(os);
        StringBuilder ct = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                + "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>"
                + "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>");
        for (int i = 1; i <= abas.size(); i++)
            ct.append("<Override PartName=\"/xl/worksheets/sheet").append(i)
                    .append(".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>");
        ct.append("</Types>");
        put(z, "[Content_Types].xml", ct.toString());
        put(z, "_rels/.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>"
                + "</Relationships>");
        StringBuilder wb = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\""
                + " xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets>");
        StringBuilder rels = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">");
        for (int i = 1; i <= abas.size(); i++) {
            wb.append("<sheet name=\"").append(esc(abas.get(i - 1).nome)).append("\" sheetId=\"").append(i)
                    .append("\" r:id=\"rId").append(i).append("\"/>");
            rels.append("<Relationship Id=\"rId").append(i)
                    .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet")
                    .append(i).append(".xml\"/>");
        }
        StringBuilder nomes = new StringBuilder();
        for (int i = 0; i < abas.size(); i++) {
            Aba a = abas.get(i);
            if (a.linhaFiltro > 0 && a.colsFiltro > 0 && a.linhas.size() >= a.linhaFiltro) {
                nomes.append("<definedName name=\"_xlnm._FilterDatabase\" localSheetId=\"").append(i).append("\" hidden=\"1\">'")
                        .append(esc(a.nome.replace("'", "''"))).append("'!$A$").append(a.linhaFiltro).append(":$")
                        .append(col(a.colsFiltro - 1)).append("$").append(a.linhas.size()).append("</definedName>");
            }
        }
        wb.append("</sheets>");
        if (nomes.length() > 0) wb.append("<definedNames>").append(nomes).append("</definedNames>");
        wb.append("</workbook>");
        rels.append("<Relationship Id=\"rId").append(abas.size() + 1)
                .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>");
        rels.append("</Relationships>");
        put(z, "xl/workbook.xml", wb.toString());
        put(z, "xl/_rels/workbook.xml.rels", rels.toString());
        put(z, "xl/styles.xml", estilos());
        for (int i = 0; i < abas.size(); i++) put(z, "xl/worksheets/sheet" + (i + 1) + ".xml", planilha(abas.get(i)));
        z.finish();
    }

    private static String estilos() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
                + "<numFmts count=\"2\"><numFmt numFmtId=\"164\" formatCode=\"0.0%\"/>"
                + "<numFmt numFmtId=\"165\" formatCode=\"&quot;R$&quot; #,##0.00\"/></numFmts>"
                + "<fonts count=\"3\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font>"
                + "<font><b/><sz val=\"11\"/><color rgb=\"FFFFFFFF\"/><name val=\"Calibri\"/></font>"
                + "<font><b/><sz val=\"14\"/><color rgb=\"FF14213D\"/><name val=\"Calibri\"/></font></fonts>"
                + "<fills count=\"3\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill>"
                + "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF14213D\"/><bgColor indexed=\"64\"/></patternFill></fill></fills>"
                + "<borders count=\"2\"><border><left/><right/><top/><bottom/><diagonal/></border>"
                + "<border><left style=\"thin\"><color rgb=\"FFBFBFBF\"/></left><right style=\"thin\"><color rgb=\"FFBFBFBF\"/></right>"
                + "<top style=\"thin\"><color rgb=\"FFBFBFBF\"/></top><bottom style=\"thin\"><color rgb=\"FFBFBFBF\"/></bottom><diagonal/></border></borders>"
                + "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>"
                + "<cellXfs count=\"7\">"
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyBorder=\"1\"/>"
                + "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"1\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\"><alignment vertical=\"center\" wrapText=\"1\"/></xf>"
                + "<xf numFmtId=\"164\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyNumberFormat=\"1\" applyBorder=\"1\"/>"
                + "<xf numFmtId=\"165\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyNumberFormat=\"1\" applyBorder=\"1\"/>"
                + "<xf numFmtId=\"4\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyNumberFormat=\"1\" applyBorder=\"1\"/>"
                + "<xf numFmtId=\"0\" fontId=\"2\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/>"
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyBorder=\"1\" applyAlignment=\"1\"><alignment vertical=\"top\" wrapText=\"1\"/></xf>"
                + "</cellXfs><cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>"
                + "</styleSheet>";
    }

    private static String planilha(Aba a) {
        StringBuilder s = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\""
                + " xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">");
        if (a.congelarLinhas > 0) {
            s.append("<sheetViews><sheetView workbookViewId=\"0\"><pane ySplit=\"").append(a.congelarLinhas)
                    .append("\" topLeftCell=\"A").append(a.congelarLinhas + 1)
                    .append("\" activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews>");
        }
        if (a.larguras != null && a.larguras.length > 0) {
            s.append("<cols>");
            for (int i = 0; i < a.larguras.length; i++)
                s.append("<col min=\"").append(i + 1).append("\" max=\"").append(i + 1).append("\" width=\"")
                        .append(a.larguras[i]).append("\" customWidth=\"1\"/>");
            s.append("</cols>");
        }
        s.append("<sheetData>");
        for (int r = 0; r < a.linhas.size(); r++) {
            List<Cel> l = a.linhas.get(r);
            s.append("<row r=\"").append(r + 1).append("\">");
            for (int ci = 0; ci < l.size(); ci++) {
                Cel cel = l.get(ci);
                if (cel == null || cel.v == null) {
                    if (cel != null && cel.estilo != NORMAL)
                        s.append("<c r=\"").append(col(ci)).append(r + 1).append("\" s=\"").append(cel.estilo).append("\"/>");
                    continue;
                }
                String ref = col(ci) + (r + 1);
                if (cel.v instanceof Number) {
                    double d = ((Number) cel.v).doubleValue();
                    if (Double.isNaN(d) || Double.isInfinite(d)) continue;
                    s.append("<c r=\"").append(ref).append("\" s=\"").append(cel.estilo).append("\"><v>")
                            .append(num(d)).append("</v></c>");
                } else {
                    s.append("<c r=\"").append(ref).append("\" s=\"").append(cel.estilo).append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                            .append(esc(String.valueOf(cel.v))).append("</t></is></c>");
                }
            }
            s.append("</row>");
        }
        s.append("</sheetData>");
        if (a.linhaFiltro > 0 && a.colsFiltro > 0 && a.linhas.size() >= a.linhaFiltro)
            s.append("<autoFilter ref=\"A").append(a.linhaFiltro).append(":").append(col(a.colsFiltro - 1)).append(a.linhas.size()).append("\"/>");
        s.append("<pageMargins left=\"0.5\" right=\"0.5\" top=\"0.75\" bottom=\"0.75\" header=\"0.3\" footer=\"0.3\"/>");
        s.append("</worksheet>");
        return s.toString();
    }

    static String col(int i) {
        StringBuilder b = new StringBuilder();
        i++;
        while (i > 0) { int m = (i - 1) % 26; b.insert(0, (char) ('A' + m)); i = (i - 1) / 26; }
        return b.toString();
    }

    private static String num(double d) {
        if (d == Math.rint(d) && Math.abs(d) < 1e15) return String.valueOf((long) d);
        return Double.toString(d);
    }

    static String esc(String s) {
        StringBuilder b = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            switch (ch) {
                case '&': b.append("&amp;"); break;
                case '<': b.append("&lt;"); break;
                case '>': b.append("&gt;"); break;
                case '"': b.append("&quot;"); break;
                default:
                    if (ch < 0x20 && ch != '\t' && ch != '\n' && ch != '\r') b.append(' ');
                    else b.append(ch);
            }
        }
        return b.toString();
    }

    private static void put(ZipOutputStream z, String nome, String conteudo) throws IOException {
        z.putNextEntry(new ZipEntry(nome));
        z.write(conteudo.getBytes(StandardCharsets.UTF_8));
        z.closeEntry();
    }
}
