package br.fakiani.chsfotos;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongConsumer;

/** Itens da medição do andar: cadastro, ambientes de cada item, retenção, importação e exportação. */
public class ItensActivity extends Activity {

    private String andar;
    private Planta planta;
    private LinearLayout lista;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        andar = getIntent().getStringExtra("andar");
        try { planta = Planta.carregar(this, andar); } catch (Exception e) { finish(); return; }
        setTitle("Itens da medição");
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.FUNDO);
        lista = new LinearLayout(this);
        lista.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 14);
        lista.setPadding(p, p, p, p);
        sv.addView(lista);
        setContentView(sv);
    }

    @Override protected void onResume() {
        super.onResume();
        montar();
    }

    private void montar() {
        lista.removeAllViews();
        List<Medicao.Item> itens = Medicao.itens(this, andar);
        float ret = Medicao.retencao(this);
        TextView info = Ui.texto(this, "Retenção: " + Medicao.fmtPct(ret) + " (barra de 0 a " + Medicao.maximo(this) + "%).  "
                + "Toque num item para editar ou escolher os ambientes.", 13, Ui.CINZA, false);
        lista.addView(info);
        if (itens.isEmpty()) {
            TextView t = Ui.texto(this, "Nenhum item cadastrado.\n\nUse \"Novo item\" no menu para cadastrar itens de teste. "
                    + "A importação da planilha de medição entra quando o formato estiver definido.", 16, Ui.CINZA, false);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(this, 50), 0, 0);
            lista.addView(t);
            return;
        }
        Map<Long, List<Medicao.ItemAmb>> porItem = new HashMap<>();
        for (Medicao.ItemAmb x : Medicao.doAndar(this, andar, null))
            porItem.computeIfAbsent(x.itemId, k -> new ArrayList<>()).add(x);
        int max = Medicao.maximo(this);
        for (Medicao.Item it : itens) {
            List<Medicao.ItemAmb> g = porItem.get(it.id);
            if (g == null) g = new ArrayList<>();
            float pct = Medicao.ponderado(g);
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            int p = Ui.dp(this, 14);
            card.setPadding(p, p, p, p);
            card.setBackground(Ui.fundo(this, Ui.BRANCO, 12));
            LinearLayout l1 = new LinearLayout(this);
            l1.setOrientation(LinearLayout.HORIZONTAL);
            l1.addView(Ui.texto(this, it.titulo(), 16, Ui.TEXTO, true), new LinearLayout.LayoutParams(0, -2, 1));
            TextView tp = Ui.texto(this, Medicao.fmtPct(pct), 18, ChecklistActivity.corPct(pct, max), true);
            tp.setPadding(Ui.dp(this, 10), 0, 0, 0);
            l1.addView(tp);
            card.addView(l1);
            ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            pb.setMax(1000);
            pb.setProgress(Math.round(pct * 10));
            pb.setProgressTintList(android.content.res.ColorStateList.valueOf(ChecklistActivity.corPct(pct, max)));
            LinearLayout.LayoutParams lpb = new LinearLayout.LayoutParams(-1, Ui.dp(this, 10));
            lpb.topMargin = Ui.dp(this, 6);
            card.addView(pb, lpb);
            StringBuilder sub = new StringBuilder(Ui.plural(g.size(), "ambiente", "ambientes"));
            if (!it.unidade.isEmpty()) sub.append("  ·  ").append(it.unidade);
            if (!it.fase.isEmpty()) sub.append("  ·  fase ").append(it.fase);
            if (it.preco != null) sub.append("  ·  R$ ").append(Medicao.fmtNum(it.preco)).append("/").append(it.unidade.isEmpty() ? "un" : it.unidade);
            card.addView(Ui.texto(this, sub.toString(), 13, Ui.CINZA, false));
            final List<Medicao.ItemAmb> fg = g;
            card.setOnClickListener(v -> opcoes(it, fg));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = Ui.dp(this, 10);
            lista.addView(card, lp);
        }
    }

    private void opcoes(Medicao.Item it, List<Medicao.ItemAmb> g) {
        String[] op = {"Editar item", "Escolher ambientes", "Avanço por ambiente", "Excluir item"};
        new AlertDialog.Builder(this).setTitle(it.titulo()).setItems(op, (d, w) -> {
            switch (w) {
                case 0: editarItem(this, andar, it, id -> montar()); break;
                case 1: escolherAmbientes(it); break;
                case 2: avancoPorAmbiente(it, g); break;
                case 3:
                    new AlertDialog.Builder(this).setTitle("Excluir item?")
                            .setMessage(it.titulo() + "\n\nO item sai de todos os ambientes e seus lançamentos são apagados.")
                            .setPositiveButton("Excluir", (d2, w2) -> { Medicao.excluirItem(this, it.id); montar(); })
                            .setNegativeButton("Cancelar", null).show();
                    break;
            }
        }).show();
    }

    private void avancoPorAmbiente(Medicao.Item it, List<Medicao.ItemAmb> g) {
        if (g.isEmpty()) { Toast.makeText(this, "O item ainda não está em nenhum ambiente", Toast.LENGTH_SHORT).show(); return; }
        String[] l = new String[g.size()];
        for (int i = 0; i < g.size(); i++) {
            Medicao.ItemAmb x = g.get(i);
            l[i] = x.ambNome + "  –  " + Medicao.fmtPct(x.pct) + (x.qtd != null ? "  (" + Medicao.fmtNum(x.qtd) + " " + it.unidade + ")" : "");
        }
        new AlertDialog.Builder(this).setTitle(it.titulo()).setItems(l, (d, w) -> {
            Medicao.ItemAmb x = g.get(w);
            startActivity(new Intent(this, ChecklistActivity.class).putExtra("andar", andar).putExtra("amb", x.ambId).putExtra("nome", x.ambNome));
        }).setNegativeButton("Fechar", null).show();
    }

    private void escolherAmbientes(Medicao.Item it) {
        List<Planta.Ambiente> ambs = planta.ordenados();
        Map<Integer, Medicao.ItemAmb> atuais = new HashMap<>();
        for (Medicao.ItemAmb x : Medicao.doItem(this, it.id)) atuais.put(x.ambId, x);
        String[] nomes = new String[ambs.size()];
        boolean[] marc = new boolean[ambs.size()];
        for (int i = 0; i < ambs.size(); i++) { nomes[i] = ambs.get(i).nome; marc[i] = atuais.containsKey(ambs.get(i).id); }
        new AlertDialog.Builder(this).setTitle("Ambientes de " + it.titulo())
                .setMultiChoiceItems(nomes, marc, (d, w, ch) -> marc[w] = ch)
                .setPositiveButton("Salvar", (d, w) -> {
                    List<Medicao.ItemAmb> remover = new ArrayList<>();
                    for (int i = 0; i < ambs.size(); i++) {
                        Planta.Ambiente a = ambs.get(i);
                        Medicao.ItemAmb x = atuais.get(a.id);
                        if (marc[i] && x == null) Medicao.vincular(this, it.id, a.id, a.nome, null);
                        if (!marc[i] && x != null) remover.add(x);
                    }
                    if (remover.isEmpty()) { montar(); return; }
                    new AlertDialog.Builder(this).setTitle("Remover de " + Ui.plural(remover.size(), "ambiente", "ambientes") + "?")
                            .setMessage("Os lançamentos deste item nesses ambientes serão apagados.")
                            .setPositiveButton("Remover", (d2, w2) -> { for (Medicao.ItemAmb x : remover) Medicao.desvincular(this, x.id); montar(); })
                            .setNegativeButton("Manter", (d2, w2) -> montar()).show();
                })
                .setNegativeButton("Cancelar", null).show();
    }

    /** Cadastro/edição de um item. it == null cria um novo. */
    static void editarItem(Activity a, String andar, Medicao.Item it, LongConsumer depois) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(a, 20);
        box.setPadding(p, Ui.dp(a, 4), p, 0);
        EditText cod = campo(a, box, "Código (ex.: 3.2.1)", it == null ? "" : it.codigo, InputType.TYPE_CLASS_TEXT);
        EditText desc = campo(a, box, "Descrição *", it == null ? "" : it.descricao,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        EditText un = campo(a, box, "Unidade (ex.: m², m, un)", it == null ? "" : it.unidade, InputType.TYPE_CLASS_TEXT);
        EditText pr = campo(a, box, "Preço unitário (R$, opcional)", it == null || it.preco == null ? "" : Medicao.fmtNum(it.preco),
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText fase = campo(a, box, "Fase (opcional)", it == null ? "" : it.fase, InputType.TYPE_CLASS_TEXT);
        ScrollView sv = new ScrollView(a);
        sv.addView(box);
        AlertDialog d = new AlertDialog.Builder(a).setTitle(it == null ? "Novo item" : "Editar item").setView(sv)
                .setPositiveButton("Salvar", null).setNegativeButton("Cancelar", null).create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (desc.getText().toString().trim().isEmpty()) { desc.setError("Informe a descrição"); return; }
            Medicao.Item n = it != null ? it : new Medicao.Item();
            n.andar = andar;
            n.codigo = cod.getText().toString().trim();
            n.descricao = desc.getText().toString().trim();
            n.unidade = un.getText().toString().trim();
            n.preco = Medicao.lerNum(pr.getText().toString());
            n.fase = fase.getText().toString().trim();
            long id = Medicao.salvarItem(a, n);
            d.dismiss();
            depois.accept(id);
        }));
        d.show();
    }

    private static EditText campo(Activity a, LinearLayout box, String dica, String valor, int tipo) {
        TextView t = Ui.texto(a, dica, 12, Ui.CINZA, false);
        t.setPadding(0, Ui.dp(a, 10), 0, 0);
        box.addView(t);
        EditText e = new EditText(a);
        e.setInputType(tipo);
        e.setText(valor);
        box.addView(e, new LinearLayout.LayoutParams(-1, -2));
        return e;
    }

    /** Retenção (%), de 0 a 30. 0% faz a barra ir até 100%. */
    static void configurarRetencao(Activity a, Runnable depois) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(a, 20);
        box.setPadding(p, Ui.dp(a, 6), p, 0);
        box.addView(Ui.texto(a, "Percentual retido em todos os itens até a liberação da retenção. "
                + "A barra de lançamento vai de 0 até 100% menos a retenção. Com 0%, a barra vai até 100%.\n\n"
                + "Mudar a retenção não altera os lançamentos já feitos.", 14, Ui.CINZA, false));
        EditText e = new EditText(a);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setText(Medicao.fmtNum((double) Medicao.retencao(a)));
        e.setHint("Retenção em %");
        box.addView(e, new LinearLayout.LayoutParams(-1, -2));
        AlertDialog d = new AlertDialog.Builder(a).setTitle("Retenção").setView(box)
                .setPositiveButton("Salvar", null).setNegativeButton("Cancelar", null).create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            Double r = Medicao.lerNum(e.getText().toString());
            if (r == null || r < 0 || r > 30) { e.setError("Informe um valor entre 0 e 30"); return; }
            Medicao.definirRetencao(a, (float) Math.round(r));
            Toast.makeText(a, "Retenção: " + Math.round(r) + "%", Toast.LENGTH_SHORT).show();
            d.dismiss();
            if (depois != null) depois.run();
        }));
        d.show();
    }

    static void importarPlanilha(Activity a) {
        new AlertDialog.Builder(a).setTitle("Importar planilha (XLSX)")
                .setMessage("A importação será liberada quando o formato da planilha de medição estiver definido. "
                        + "Até lá, cadastre itens de teste em \"Novo item\". Na importação, os itens são atualizados sem perder os % já lançados.")
                .setPositiveButton("OK", null).show();
    }

    @Override public boolean onCreateOptionsMenu(Menu m) {
        m.add(0, 1, 0, "Novo item").setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
        m.add(0, 2, 0, "Importar planilha (XLSX)");
        m.add(0, 3, 0, "Exportar medição (XLSX)");
        m.add(0, 4, 0, "Retenção");
        return true;
    }

    @Override public boolean onOptionsItemSelected(MenuItem mi) {
        switch (mi.getItemId()) {
            case 1:
                editarItem(this, andar, null, id -> {
                    montar();
                    Medicao.Item n = Medicao.item(this, id);
                    if (n != null) escolherAmbientes(n);
                });
                return true;
            case 2: importarPlanilha(this); return true;
            case 3: Exportar.perguntar(this, andar, planta.nome); return true;
            case 4: configurarRetencao(this, this::montar); return true;
        }
        return super.onOptionsItemSelected(mi);
    }
}
