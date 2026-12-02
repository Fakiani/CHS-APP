package br.fakiani.chsfotos;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.provider.MediaStore;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static br.fakiani.chsfotos.Xlsx.c;

/** Exporta a medição de um período em .xlsx (resumo por item, por ambiente e lançamentos). */
final class Exportar {

    static final String MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    /** Pergunta o período e gera o arquivo. */
    static void perguntar(Activity a, String andar, String nomeAndar) {
        String fim = Db.hoje();
        String ultimo = a.getSharedPreferences("chs", Context.MODE_PRIVATE).getString("export_fim_" + andar, null);
        String ini = ultimo != null ? somarDias(ultimo, 1) : Medicao.primeiraData(a, andar);
        if (ini == null || ini.compareTo(fim) > 0) ini = fim;
        final String[] per = {ini, fim};

        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(a, 20);
        box.setPadding(p, Ui.dp(a, 8), p, 0);
        TextView info = Ui.texto(a, "O arquivo traz o % acumulado até o dia anterior ao início, o % do período e o acumulado até o fim.", 14, Ui.CINZA, false);
        box.addView(info);
        Button bIni = Ui.botao(a, "", 0xFFE7ECF5, Ui.AZUL);
        Button bFim = Ui.botao(a, "", 0xFFE7ECF5, Ui.AZUL);
        Runnable atualizar = () -> {
            bIni.setText("Início:  " + Ui.dataBr(per[0]));
            bFim.setText("Fim:  " + Ui.dataBr(per[1]));
        };
        atualizar.run();
        bIni.setOnClickListener(v -> escolherData(a, per[0], d -> { per[0] = d; atualizar.run(); }));
        bFim.setOnClickListener(v -> escolherData(a, per[1], d -> { per[1] = d; atualizar.run(); }));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Ui.dp(a, 46));
        lp.topMargin = Ui.dp(a, 12);
        box.addView(bIni, lp);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(-1, Ui.dp(a, 46));
        lp2.topMargin = Ui.dp(a, 8);
        box.addView(bFim, lp2);

        new AlertDialog.Builder(a).setTitle("Exportar medição (XLSX)").setView(box)
                .setPositiveButton("Exportar", (d, w) -> {
                    if (per[0].compareTo(per[1]) > 0) {
                        Toast.makeText(a, "O início deve ser antes do fim", Toast.LENGTH_LONG).show();
                        return;
                    }
                    gerar(a, andar, nomeAndar, per[0], per[1]);
                })
                .setNegativeButton("Cancelar", null).show();
    }

    interface AoEscolher { void data(String iso); }

    static void escolherData(Activity a, String iso, AoEscolher cb) {
        Calendar cal = Calendar.getInstance();
        try { cal.setTime(new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso)); } catch (Exception ignored) { }
        new DatePickerDialog(a, (v, y, m, d) -> cb.data(String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d)),
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    static String somarDias(String iso, int n) {
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            Calendar cal = Calendar.getInstance();
            cal.setTime(f.parse(iso));
            cal.add(Calendar.DAY_OF_MONTH, n);
            return f.format(cal.getTime());
        } catch (Exception e) { return iso; }
    }

    private static void gerar(Activity a, String andar, String nomeAndar, String ini, String fim) {
        Toast.makeText(a, "Gerando planilha…", Toast.LENGTH_SHORT).show();
        Ui.fundo.execute(() -> {
            try {
                String nome = "Medicao_CHS_" + andar + "_" + ini + "_a_" + fim + ".xlsx";
                Uri u = salvar(a, nome, montar(a, andar, nomeAndar, ini, fim));
                a.getSharedPreferences("chs", Context.MODE_PRIVATE).edit().putString("export_fim_" + andar, fim).apply();
                Ui.main.post(() -> new AlertDialog.Builder(a).setTitle("Planilha gerada")
                        .setMessage(nome + "\n\nSalva em Downloads/CHS Fotos.")
                        .setPositiveButton("Compartilhar", (d, w) -> {
                            List<Uri> l = new ArrayList<>();
                            l.add(u);
                            a.startActivity(Midia.compartilhar(l, "Medição CHS – " + nomeAndar + " – " + Ui.dataBr(ini) + " a " + Ui.dataBr(fim), MIME));
                        })
                        .setNegativeButton("OK", null).show());
            } catch (Exception e) {
                Ui.main.post(() -> Toast.makeText(a, "Erro ao gerar a planilha: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        });
    }

    static Xlsx montar(Context c, String andar, String nomeAndar, String ini, String fim) {
        float ret = Medicao.retencao(c);
        String antes = somarDias(ini, -1);
        List<Medicao.ItemAmb> atual = Medicao.doAndar(c, andar, fim);
        List<Medicao.ItemAmb> anterior = Medicao.doAndar(c, andar, antes);
        Map<Long, Medicao.ItemAmb> antPorId = new HashMap<>();
        for (Medicao.ItemAmb x : anterior) antPorId.put(x.id, x);
        String gerado = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(new Date());
        String periodo = "Período: " + Ui.dataBr(ini) + " a " + Ui.dataBr(fim);
        String retTxt = "Retenção: " + Medicao.fmtPct(ret) + " (o % medido vai até " + Medicao.fmtPct(100 - ret) + " até a liberação da retenção)";

        Xlsx x = new Xlsx();

        // ---- aba 1: resumo por item ----
        x.aba("Medição", 12, 46, 8, 10, 13, 15, 16, 12, 12, 12, 16, 16);
        x.linha(c("Medição – CHS – " + nomeAndar, Xlsx.TITULO));
        x.linha(c(periodo, Xlsx.NORMAL));
        x.linha(c(retTxt, Xlsx.NORMAL));
        x.linha(c("Gerado em " + gerado + " pelo app CHS Fotos", Xlsx.NORMAL));
        x.linha();
        x.linha(h("Código"), h("Descrição"), h("Unid."), h("Fase"), h("Quantidade"), h("Preço unit."), h("Valor total"),
                h("% acum. anterior"), h("% do período"), h("% acum. atual"), h("Valor do período"), h("Valor acumulado"));
        int cab = x.linhas();
        Map<Long, List<Medicao.ItemAmb>> porItem = new LinkedHashMap<>();
        for (Medicao.ItemAmb ia : atual) porItem.computeIfAbsent(ia.itemId, k -> new ArrayList<>()).add(ia);
        double totPer = 0, totAc = 0, totVal = 0;
        boolean temValor = false;
        for (List<Medicao.ItemAmb> g : porItem.values()) {
            Medicao.Item it = g.get(0).item;
            List<Medicao.ItemAmb> gAnt = new ArrayList<>();
            Double qtot = 0.0;
            for (Medicao.ItemAmb ia : g) {
                Medicao.ItemAmb ant = antPorId.get(ia.id);
                gAnt.add(ant != null ? ant : ia0(ia));
                if (qtot != null) qtot = ia.qtd == null ? null : qtot + ia.qtd;
            }
            float pAnt = Medicao.ponderado(gAnt), pAt = Medicao.ponderado(g), pPer = pAt - pAnt;
            Double valor = (qtot != null && it.preco != null) ? qtot * it.preco : null;
            Double vPer = valor == null ? null : valor * pPer / 100.0;
            Double vAc = valor == null ? null : valor * pAt / 100.0;
            if (valor != null) { temValor = true; totVal += valor; totPer += vPer; totAc += vAc; }
            x.linha(c(it.codigo, Xlsx.NORMAL), c(it.descricao, Xlsx.QUEBRA), c(it.unidade, Xlsx.NORMAL), c(it.fase, Xlsx.NORMAL),
                    c(qtot, Xlsx.NUM), c(it.preco, Xlsx.MOEDA), c(valor, Xlsx.MOEDA),
                    c(pAnt / 100.0, Xlsx.PCT), c(pPer / 100.0, Xlsx.PCT), c(pAt / 100.0, Xlsx.PCT),
                    c(vPer, Xlsx.MOEDA), c(vAc, Xlsx.MOEDA));
        }
        x.cabecalhoNaLinha(cab, 12);
        if (temValor) {
            x.linha(c("TOTAL", Xlsx.CABECALHO), c("", Xlsx.CABECALHO), c("", Xlsx.CABECALHO), c("", Xlsx.CABECALHO), c("", Xlsx.CABECALHO),
                    c("", Xlsx.CABECALHO), c(totVal, Xlsx.MOEDA), c(totVal == 0 ? null : (totAc - totPer) / totVal, Xlsx.PCT),
                    c(totVal == 0 ? null : totPer / totVal, Xlsx.PCT), c(totVal == 0 ? null : totAc / totVal, Xlsx.PCT),
                    c(totPer, Xlsx.MOEDA), c(totAc, Xlsx.MOEDA));
        }
        if (porItem.isEmpty()) x.linha(c("Nenhum item cadastrado.", Xlsx.NORMAL));

        // ---- aba 2: por ambiente ----
        x.aba("Por ambiente", 34, 12, 46, 8, 12, 12, 12, 12, 11, 14, 40);
        x.linha(h("Ambiente"), h("Código"), h("Descrição"), h("Unid."), h("Quantidade"), h("% acum. anterior"), h("% do período"),
                h("% acum. atual"), h("Retenção liberada"), h("Última atualização"), h("Última observação"));
        x.cabecalhoNaLinha(1, 11);
        List<Medicao.ItemAmb> ord = new ArrayList<>(atual);
        ord.sort((p, q) -> {
            int k = p.ambNome.compareToIgnoreCase(q.ambNome);
            return k != 0 ? k : p.item.codigo.compareToIgnoreCase(q.item.codigo);
        });
        for (Medicao.ItemAmb ia : ord) {
            Medicao.ItemAmb ant = antPorId.get(ia.id);
            float pAnt = ant == null ? 0 : ant.pct;
            x.linha(c(ia.ambNome, Xlsx.NORMAL), c(ia.item.codigo, Xlsx.NORMAL), c(ia.item.descricao, Xlsx.QUEBRA), c(ia.item.unidade, Xlsx.NORMAL),
                    c(ia.qtd, Xlsx.NUM), c(pAnt / 100.0, Xlsx.PCT), c((ia.pct - pAnt) / 100.0, Xlsx.PCT), c(ia.pct / 100.0, Xlsx.PCT),
                    c(ia.liberada ? "Sim" : "Não", Xlsx.NORMAL), c(ia.ultData == null ? "" : Ui.dataBr(ia.ultData), Xlsx.NORMAL),
                    c(ia.ultObs == null ? "" : ia.ultObs, Xlsx.QUEBRA));
        }

        // ---- aba 3: lançamentos do período ----
        x.aba("Lançamentos", 12, 8, 34, 12, 46, 10, 22, 50);
        x.linha(h("Data"), h("Hora"), h("Ambiente"), h("Código"), h("Descrição"), h("% medido"), h("Tipo"), h("Observação"));
        x.cabecalhoNaLinha(1, 8);
        Map<Long, Medicao.ItemAmb> porId = new HashMap<>();
        for (Medicao.ItemAmb ia : atual) porId.put(ia.id, ia);
        for (Medicao.Lanc l : Medicao.lancsPeriodo(c, andar, ini, fim)) {
            Medicao.ItemAmb ia = porId.get(l.itemAmbId);
            if (ia == null) continue;
            x.linha(c(Ui.dataBr(l.data), Xlsx.NORMAL), c(Db.hora(l.ts), Xlsx.NORMAL), c(ia.ambNome, Xlsx.NORMAL), c(ia.item.codigo, Xlsx.NORMAL),
                    c(ia.item.descricao, Xlsx.QUEBRA), c(l.pct / 100.0, Xlsx.PCT),
                    c(l.liberacao ? "Liberação de retenção" : "Lançamento", Xlsx.NORMAL), c(l.obs == null ? "" : l.obs, Xlsx.QUEBRA));
        }
        return x;
    }

    private static Medicao.ItemAmb ia0(Medicao.ItemAmb ref) {
        Medicao.ItemAmb z = new Medicao.ItemAmb();
        z.id = ref.id;
        z.qtd = ref.qtd;
        z.item = ref.item;
        z.pct = 0;
        return z;
    }

    private static Xlsx.Cel h(String s) { return c(s, Xlsx.CABECALHO); }

    private static Uri salvar(Context c, String nome, Xlsx x) throws Exception {
        ContentResolver r = c.getContentResolver();
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, nome);
        v.put(MediaStore.MediaColumns.MIME_TYPE, MIME);
        v.put(MediaStore.MediaColumns.RELATIVE_PATH, Midia.PASTA_ZIP);
        v.put(MediaStore.MediaColumns.IS_PENDING, 1);
        Uri u = r.insert(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), v);
        if (u == null) throw new Exception("não foi possível criar o arquivo");
        try (OutputStream os = r.openOutputStream(u)) {
            if (os == null) throw new Exception("não foi possível gravar o arquivo");
            x.gravar(os);
        } catch (Exception e) {
            Midia.apagar(c, u);
            throw e;
        }
        ContentValues f = new ContentValues();
        f.put(MediaStore.MediaColumns.IS_PENDING, 0);
        r.update(u, f, null, null);
        return u;
    }
}
