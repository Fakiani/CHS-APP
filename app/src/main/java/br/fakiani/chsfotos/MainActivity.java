package br.fakiani.chsfotos;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity implements PlanView.Listener {

    private static final int REQ_CAMERA = 1, REQ_GALERIA = 2;

    private SharedPreferences prefs;
    private Planta planta;
    private PlanView plan;
    private TextView titulo, aviso;
    private Button btCadastro;
    private boolean cadastro;
    private LinearLayout legenda;
    private TextView legendaTxt;
    private String modoCor = "fotos";   // fotos | geral | item
    private long corItem = -1;

    // painel do ambiente (modo cadastro)
    private Dialog painel;
    private Planta.Ambiente painelAmb;
    private float painelX, painelY;
    private TextView painelNome, painelInfo;
    private LinearLayout painelMiniaturas;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Ui.AZUL);
        prefs = getSharedPreferences("chs", MODE_PRIVATE);
        cadastro = b != null && b.getBoolean("cadastro");

        FrameLayout raiz = new FrameLayout(this);
        plan = new PlanView(this);
        raiz.addView(plan, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout topo = new LinearLayout(this);
        topo.setOrientation(LinearLayout.VERTICAL);
        LinearLayout barra = new LinearLayout(this);
        barra.setOrientation(LinearLayout.HORIZONTAL);
        barra.setGravity(Gravity.CENTER_VERTICAL);
        barra.setBackgroundColor(Ui.AZUL);
        int p = Ui.dp(this, 12);
        barra.setPadding(p, Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8));
        LinearLayout tit = new LinearLayout(this);
        tit.setOrientation(LinearLayout.VERTICAL);
        titulo = Ui.texto(this, "", 16, Ui.BRANCO, true);
        tit.addView(titulo);
        tit.addView(Ui.texto(this, "CHS – Sorocaba  ·  toque para trocar ▾", 12, 0xFFB9C3D9, false));
        tit.setOnClickListener(v -> trocarPlanta());
        barra.addView(tit, new LinearLayout.LayoutParams(0, -2, 1));
        Button btFotos = Ui.botao(this, "Fotos", 0xFF2B3A5E, Ui.BRANCO);
        btFotos.setOnClickListener(v -> startActivity(new Intent(this, DatasActivity.class).putExtra("andar", planta.id)));
        barra.addView(btFotos, new LinearLayout.LayoutParams(-2, Ui.dp(this, 40)));
        TextView menu = Ui.texto(this, "⋮", 26, Ui.BRANCO, true);
        menu.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 12), 0);
        menu.setOnClickListener(this::abrirMenu);
        barra.addView(menu);
        topo.addView(barra);
        aviso = Ui.texto(this, "Modo cadastro ligado: toque no ambiente para fotografar", 14, Ui.BRANCO, true);
        aviso.setBackgroundColor(Ui.LARANJA);
        aviso.setGravity(Gravity.CENTER);
        aviso.setPadding(p, Ui.dp(this, 6), p, Ui.dp(this, 6));
        topo.addView(aviso);
        raiz.addView(topo, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

        btCadastro = Ui.botao(this, "", Ui.AZUL, Ui.BRANCO);
        btCadastro.setTextSize(16);
        btCadastro.setElevation(Ui.dp(this, 6));
        btCadastro.setOnClickListener(v -> definirCadastro(!cadastro));
        FrameLayout.LayoutParams lpb = new FrameLayout.LayoutParams(-2, Ui.dp(this, 54), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        lpb.bottomMargin = Ui.dp(this, 22);
        raiz.addView(btCadastro, lpb);

        Button btAjustar = Ui.botao(this, "⤢", Ui.BRANCO, Ui.AZUL);
        btAjustar.setTextSize(20);
        btAjustar.setElevation(Ui.dp(this, 4));
        btAjustar.setOnClickListener(v -> plan.ajustar());
        FrameLayout.LayoutParams lpa = new FrameLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 48), Gravity.BOTTOM | Gravity.END);
        lpa.setMargins(0, 0, Ui.dp(this, 14), Ui.dp(this, 25));
        raiz.addView(btAjustar, lpa);

        legenda = new LinearLayout(this);
        legenda.setOrientation(LinearLayout.VERTICAL);
        legenda.setBackground(Ui.fundo(this, 0xF2FFFFFF, 10));
        legenda.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        legenda.setElevation(Ui.dp(this, 3));
        legendaTxt = Ui.texto(this, "", 12, Ui.AZUL, true);
        legendaTxt.setMaxWidth(Ui.dp(this, 170));
        legenda.addView(legendaTxt);
        android.view.View faixa = new android.view.View(this);
        android.graphics.drawable.GradientDrawable gr = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{ChecklistActivity.corPct(1, 95), ChecklistActivity.corPct(47, 95), ChecklistActivity.corPct(95, 95)});
        gr.setCornerRadius(Ui.dp(this, 3));
        faixa.setBackground(gr);
        LinearLayout.LayoutParams lpf = new LinearLayout.LayoutParams(Ui.dp(this, 150), Ui.dp(this, 8));
        lpf.topMargin = Ui.dp(this, 4);
        legenda.addView(faixa, lpf);
        legenda.addView(Ui.texto(this, "0%                    concluído", 11, Ui.CINZA, false));
        legenda.setOnClickListener(v -> escolherCor());
        FrameLayout.LayoutParams lpl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START);
        lpl.setMargins(Ui.dp(this, 10), 0, 0, Ui.dp(this, 90));
        raiz.addView(legenda, lpl);
        legenda.setVisibility(View.GONE);

        setContentView(raiz);

        // abre na última planta usada; na primeira vez, na primeira da lista (menor pavimento)
        List<Planta.Info> plantas = Planta.listar(this);
        String andar = prefs.getString("andar", null);
        boolean existe = false;
        for (Planta.Info i : plantas) if (i.id.equals(andar)) existe = true;
        if (!existe) andar = plantas.isEmpty() ? "1andar" : plantas.get(0).id;
        abrirAndar(andar);
        definirCadastro(cadastro);
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putBoolean("cadastro", cadastro);
    }

    private void abrirAndar(String id) {
        try {
            boolean troca = planta != null && !planta.id.equals(id);
            planta = Planta.carregar(this, id);
            prefs.edit().putString("andar", id).apply();
            if (troca) {
                plan.selecionar(null);
                plan.marcar(null);
                if ("item".equals(modoCor)) modoCor = "geral";   // o item escolhido era da outra planta
            }
            titulo.setText(planta.titulo());
            plan.configurar(planta, this);
            atualizarMarcas();
        } catch (Exception e) {
            new AlertDialog.Builder(this).setTitle("Erro ao abrir a planta").setMessage(String.valueOf(e)).show();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        atualizarMarcas();
        if (painel != null && painel.isShowing()) atualizarPainel();
    }

    private void atualizarMarcas() {
        if (planta == null) return;
        Db db = Db.get(this);
        List<Db.Foto> todas = db.doAndar(planta.id);
        float[] pts = new float[todas.size() * 2];
        for (int i = 0; i < todas.size(); i++) { pts[2 * i] = todas.get(i).x; pts[2 * i + 1] = todas.get(i).y; }
        plan.marcas(db.ambientesComFotos(planta.id), pts);
        atualizarCores();
    }

    private void atualizarCores() {
        if (planta == null || legenda == null) return;
        if ("fotos".equals(modoCor)) {
            plan.cores(null, Medicao.maximo(this));
            legenda.setVisibility(View.GONE);
            return;
        }
        Long item = "item".equals(modoCor) ? corItem : null;
        plan.cores(Medicao.porAmbiente(this, planta.id, item), Medicao.maximo(this));
        String nomeCor = "Avanço geral";
        if (item != null) {
            Medicao.Item it = Medicao.item(this, item);
            nomeCor = it == null ? "Item removido" : "Avanço: " + it.titulo();
        }
        legendaTxt.setText(nomeCor);
        legenda.setVisibility(View.VISIBLE);
    }

    private void escolherCor() {
        List<Medicao.Item> itens = Medicao.itens(this, planta.id);
        String[] op = {"Fotos (ambientes com foto em verde)", "Avanço geral da medição", "Avanço de um item…"};
        new AlertDialog.Builder(this).setTitle("Cor da planta").setItems(op, (d, w) -> {
            if (w == 0) modoCor = "fotos";
            else if (w == 1) modoCor = "geral";
            else {
                if (itens.isEmpty()) { Toast.makeText(this, "Nenhum item cadastrado", Toast.LENGTH_SHORT).show(); return; }
                String[] n = new String[itens.size()];
                for (int i = 0; i < n.length; i++) n[i] = itens.get(i).titulo();
                new AlertDialog.Builder(this).setTitle("Item").setItems(n, (d2, w2) -> {
                    modoCor = "item";
                    corItem = itens.get(w2).id;
                    atualizarCores();
                }).show();
                return;
            }
            atualizarCores();
        }).show();
    }

    private void definirCadastro(boolean on) {
        cadastro = on;
        aviso.setVisibility(on ? View.VISIBLE : View.GONE);
        btCadastro.setText(on ? "✓  Cadastro ligado  ·  desligar" : "📷  Ligar modo cadastro");
        btCadastro.setBackground(Ui.fundo(this, on ? Ui.LARANJA : Ui.AZUL, 27));
        if (!on) { plan.marcar(null); plan.selecionar(null); }
    }

    private void abrirMenu(View v) {
        PopupMenu pm = new PopupMenu(this, v);
        pm.getMenu().add(0, 1, 0, "Fotos de hoje");
        pm.getMenu().add(0, 2, 0, "Fotos por data");
        pm.getMenu().add(0, 3, 0, "Buscar ambiente");
        if (Planta.andares(this).size() > 1) pm.getMenu().add(0, 4, 0, "Trocar de planta");
        pm.getMenu().add(0, 6, 0, "Itens da medição");
        pm.getMenu().add(0, 7, 0, "Exportar medição (XLSX)");
        pm.getMenu().add(0, 8, 0, "Importar planilha (XLSX)");
        pm.getMenu().add(0, 9, 0, "Cor da planta");
        pm.getMenu().add(0, 10, 0, "Retenção");
        pm.getMenu().add(0, 5, 0, "Como usar");
        pm.setOnMenuItemClickListener(it -> {
            switch (it.getItemId()) {
                case 1:
                    startActivity(new Intent(this, DiaActivity.class).putExtra("andar", planta.id).putExtra("data", Db.hoje()));
                    return true;
                case 2:
                    startActivity(new Intent(this, DatasActivity.class).putExtra("andar", planta.id));
                    return true;
                case 3:
                    Ui.escolherAmbiente(this, planta, "Buscar ambiente", a -> {
                        plan.selecionar(a);
                        if (cadastro) abrirPainel(a, a.x, a.y);
                        else abrirHistorico(a);
                    });
                    return true;
                case 4:
                    trocarPlanta();
                    return true;
                case 5:
                    ajuda();
                    return true;
                case 6:
                    startActivity(new Intent(this, ItensActivity.class).putExtra("andar", planta.id));
                    return true;
                case 7:
                    Exportar.perguntar(this, planta.id, planta.titulo().replace(" › ", " – "));
                    return true;
                case 8:
                    ItensActivity.importarPlanilha(this);
                    return true;
                case 9:
                    escolherCor();
                    return true;
                case 10:
                    ItensActivity.configurarRetencao(this, this::atualizarCores);
                    return true;
            }
            return false;
        });
        pm.show();
    }

    /** Seletor em dois níveis: primeiro o pavimento, depois a planta (nome macro) daquele pavimento. */
    private void trocarPlanta() {
        java.util.LinkedHashMap<String, List<Planta.Info>> m = Planta.porPavimento(this);
        if (m.isEmpty()) return;
        List<String> pavs = new java.util.ArrayList<>(m.keySet());
        String[] op = new String[pavs.size()];
        for (int i = 0; i < op.length; i++) {
            String pv = pavs.get(i);
            boolean atual = planta != null && pv.equals(planta.pavimento);
            int n = m.get(pv).size();
            op[i] = (pv.isEmpty() ? "Sem pavimento" : pv) + "  (" + n + (n == 1 ? " planta)" : " plantas)") + (atual ? "  ✓" : "");
        }
        new AlertDialog.Builder(this).setTitle("Pavimento").setItems(op, (d, w) -> {
            String pv = pavs.get(w);
            List<Planta.Info> l = m.get(pv);
            String[] nomes = new String[l.size()];
            for (int i = 0; i < nomes.length; i++)
                nomes[i] = l.get(i).nome + (planta != null && l.get(i).id.equals(planta.id) ? "  ✓" : "");
            new AlertDialog.Builder(this).setTitle(pv.isEmpty() ? "Planta" : pv)
                    .setItems(nomes, (d2, w2) -> {
                        String id = l.get(w2).id;
                        if (planta == null || !id.equals(planta.id)) {
                            if (cadastro) definirCadastro(false);
                            abrirAndar(id);
                        }
                    })
                    .setNegativeButton("Voltar", (d2, w2) -> trocarPlanta()).show();
        }).show();
    }

    private void ajuda() {
        new AlertDialog.Builder(this).setTitle("Como usar")
                .setMessage("0. Para trocar de planta, toque no nome dela no alto da tela (ou no menu ⋮ › Trocar de planta): escolha o pavimento e depois o trecho, como 1º andar › Retaguarda ou Térreo › Ressonância magnética. O app abre sempre na última planta usada.\n\n"
                        + "1. Navegue pela planta com os dedos: arraste para mover e abra/feche os dedos para o zoom. Dois toques aproximam.\n\n"
                        + "2. Toque em \"Ligar modo cadastro\" e depois no ambiente onde você está. Tire uma ou várias fotos, ou escolha da galeria.\n\n"
                        + "3. Desligue o modo cadastro para navegar até o próximo ambiente.\n\n"
                        + "4. Em \"Fotos\" ficam as fotos separadas por data e por ambiente, para abrir, compartilhar no WhatsApp ou salvar em ZIP.\n\n"
                        + "5. Checklist: no painel do ambiente (ou tocando nele com o cadastro desligado), abra o Checklist e atualize o % de cada item pela barra. "
                        + "A barra vai até 100% menos a retenção (padrão 5%, ajustável no menu Retenção). Com o item no máximo, aparece \"Liberar retenção\" para levar a 100%.\n\n"
                        + "6. No menu: Itens da medição (cadastro e ambientes de cada item), Exportar medição (XLSX por período) e Cor da planta (pinta os ambientes pelo avanço).\n\n"
                        + "Com o modo cadastro desligado, tocar num ambiente mostra o resumo de fotos e do checklist. "
                        + "As fotos também ficam na galeria, no álbum \"CHS Fotos\".")
                .setPositiveButton("OK", null).show();
    }

    @Override public void onToque(float x, float y, Planta.Ambiente a) {
        if (!cadastro) {
            if (a == null) return;
            plan.selecionar(a);
            resumoAmbiente(a);
            return;
        }
        plan.marcar(new float[]{x, y});
        if (a == null) {
            new AlertDialog.Builder(this).setTitle("Ponto fora dos ambientes mapeados")
                    .setMessage("Escolha na lista o ambiente desta foto.")
                    .setPositiveButton("Escolher ambiente", (d, w) ->
                            Ui.escolherAmbiente(this, planta, "Ambiente", amb -> { plan.selecionar(amb); abrirPainel(amb, x, y); }))
                    .setNegativeButton("Cancelar", (d, w) -> plan.marcar(null)).show();
            return;
        }
        plan.selecionar(a);
        abrirPainel(a, x, y);
    }

    private void resumoAmbiente(Planta.Ambiente a) {
        int nf = Db.get(this).contar(planta.id, a.id);
        List<Medicao.ItemAmb> itens = Medicao.doAmbiente(this, planta.id, a.id);
        String msg = "Fotos: " + nf + "\nChecklist: " + (itens.isEmpty() ? "sem itens"
                : Ui.plural(itens.size(), "item", "itens") + ", avanço geral " + Medicao.fmtPct(Medicao.geral(itens)));
        new AlertDialog.Builder(this).setTitle(a.nome).setMessage(msg)
                .setPositiveButton("Checklist", (d, w) -> abrirChecklist(a))
                .setNeutralButton("Fotos", (d, w) -> {
                    if (nf > 0) abrirHistorico(a);
                    else Toast.makeText(this, a.nome + " – sem fotos ainda", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Fechar", (d, w) -> plan.selecionar(null)).show();
    }

    private void abrirChecklist(Planta.Ambiente a) {
        startActivity(new Intent(this, ChecklistActivity.class)
                .putExtra("andar", planta.id).putExtra("amb", a.id).putExtra("nome", a.nome));
    }

    private void abrirHistorico(Planta.Ambiente a) {
        startActivity(new Intent(this, AmbienteActivity.class)
                .putExtra("andar", planta.id).putExtra("amb", a.id).putExtra("nome", a.nome));
    }

    // ---------------- painel do ambiente ----------------

    private void abrirPainel(Planta.Ambiente a, float x, float y) {
        painelAmb = a;
        painelX = x;
        painelY = y;
        if (painel != null && painel.isShowing()) { atualizarPainel(); return; }

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 18);
        box.setPadding(p, p, p, p);
        box.setBackground(Ui.fundo(this, Ui.BRANCO, 18));

        painelNome = Ui.texto(this, "", 20, Ui.AZUL, true);
        box.addView(painelNome);
        painelInfo = Ui.texto(this, "", 14, Ui.CINZA, false);
        box.addView(painelInfo);

        LinearLayout acoes = new LinearLayout(this);
        acoes.setOrientation(LinearLayout.HORIZONTAL);
        acoes.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 10));
        Button foto = Ui.botao(this, "📷  Tirar foto", Ui.LARANJA, Ui.BRANCO);
        foto.setOnClickListener(v -> tirarFoto());
        Button gal = Ui.botao(this, "🖼  Da galeria", 0xFFE7ECF5, Ui.AZUL);
        gal.setOnClickListener(v -> escolherDaGaleria());
        acoes.addView(foto, Ui.peso(this, 0));
        View esp = new View(this);
        acoes.addView(esp, new LinearLayout.LayoutParams(Ui.dp(this, 10), 1));
        acoes.addView(gal, Ui.peso(this, 0));
        box.addView(acoes);

        HorizontalScrollView hs = new HorizontalScrollView(this);
        painelMiniaturas = new LinearLayout(this);
        painelMiniaturas.setOrientation(LinearLayout.HORIZONTAL);
        hs.addView(painelMiniaturas);
        box.addView(hs, new LinearLayout.LayoutParams(-1, Ui.dp(this, 84)));

        LinearLayout rod = new LinearLayout(this);
        rod.setOrientation(LinearLayout.HORIZONTAL);
        rod.setPadding(0, Ui.dp(this, 10), 0, 0);
        Button trocar = Ui.botao(this, "Trocar ambiente", Ui.BRANCO, Ui.CINZA);
        trocar.setOnClickListener(v -> Ui.escolherAmbiente(this, planta, "Ambiente correto", amb -> {
            plan.selecionar(amb);
            abrirPainel(amb, painelX, painelY);
        }));
        Button hist = Ui.botao(this, "Histórico", Ui.BRANCO, Ui.CINZA);
        hist.setOnClickListener(v -> abrirHistorico(painelAmb));
        Button check = Ui.botao(this, "✓  Checklist / % de conclusão", 0xFFE3F2E7, Ui.VERDE);
        check.setOnClickListener(v -> abrirChecklist(painelAmb));
        LinearLayout.LayoutParams lpc = new LinearLayout.LayoutParams(-1, Ui.dp(this, 46));
        lpc.topMargin = Ui.dp(this, 8);
        box.addView(check, lpc);
        Button fechar = Ui.botao(this, "Fechar", 0xFFE7ECF5, Ui.AZUL);
        fechar.setOnClickListener(v -> painel.dismiss());
        rod.addView(trocar, Ui.peso(this, 0));
        rod.addView(hist, Ui.peso(this, 0));
        rod.addView(fechar, Ui.peso(this, 0));
        box.addView(rod);

        painel = new Dialog(this);
        painel.requestWindowFeature(Window.FEATURE_NO_TITLE);
        painel.setContentView(box);
        Window w = painel.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
            w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.y = Ui.dp(this, 8);
            w.setAttributes(lp);
        }
        painel.setOnDismissListener(d -> { painel = null; plan.marcar(null); });
        atualizarPainel();
        painel.show();
    }

    private void atualizarPainel() {
        if (painelAmb == null || painelNome == null) return;
        Db db = Db.get(this);
        List<Db.Foto> hoje = db.doAmbienteNoDia(planta.id, painelAmb.id, Db.hoje());
        int total = db.contar(planta.id, painelAmb.id);
        painelNome.setText(painelAmb.nome);
        painelInfo.setText("Hoje: " + Ui.plural(hoje.size(), "foto", "fotos") + "  ·  Total: " + Ui.plural(total, "foto", "fotos"));
        painelMiniaturas.removeAllViews();
        int lado = Ui.dp(this, 80);
        for (Db.Foto f : hoje) {
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(lado, lado);
            lp.rightMargin = Ui.dp(this, 6);
            painelMiniaturas.addView(iv, lp);
            Ui.miniatura(this, iv, f.uri, 240);
            iv.setOnClickListener(v -> startActivity(new Intent(this, FotoActivity.class).putExtra("id", f.id)));
        }
        if (hoje.isEmpty()) {
            TextView t = Ui.texto(this, "As fotos de hoje deste ambiente aparecem aqui.", 13, Ui.CINZA, false);
            t.setGravity(Gravity.CENTER_VERTICAL);
            painelMiniaturas.addView(t, new LinearLayout.LayoutParams(-2, lado));
        }
    }

    private void guardarPendente(Uri u, String arquivo, long ts) {
        prefs.edit()
                .putString("p_uri", u == null ? null : u.toString())
                .putString("p_arq", arquivo)
                .putLong("p_ts", ts)
                .putInt("p_amb", painelAmb.id)
                .putFloat("p_x", painelX)
                .putFloat("p_y", painelY)
                .putString("p_andar", planta.id)
                .apply();
    }

    private void tirarFoto() {
        long ts = System.currentTimeMillis();
        String arq = Midia.nomeArquivo(planta.id, painelAmb.nome, ts);
        Uri u = Midia.criarParaCamera(this, arq, ts);
        if (u == null) { Toast.makeText(this, "Não foi possível criar o arquivo da foto", Toast.LENGTH_LONG).show(); return; }
        guardarPendente(u, arq, ts);
        Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        i.putExtra(MediaStore.EXTRA_OUTPUT, u);
        i.setClipData(ClipData.newRawUri("", u));
        i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivityForResult(i, REQ_CAMERA);
        } catch (ActivityNotFoundException e) {
            Midia.apagar(this, u);
            Toast.makeText(this, "Nenhum app de câmera encontrado", Toast.LENGTH_LONG).show();
        }
    }

    private void escolherDaGaleria() {
        guardarPendente(null, null, 0);
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try {
            startActivityForResult(Intent.createChooser(i, "Escolher fotos"), REQ_GALERIA);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Nenhuma galeria encontrada", Toast.LENGTH_LONG).show();
        }
    }

    /** Recupera o ambiente do cadastro em andamento (também se o Android fechou o app durante a câmera). */
    private Planta.Ambiente ambientePendente() {
        String andar = prefs.getString("p_andar", null);
        if (andar != null && planta != null && !andar.equals(planta.id)) abrirAndar(andar);
        Planta.Ambiente a = planta == null ? null : planta.porId.get(prefs.getInt("p_amb", -1));
        if (a != null) {
            painelAmb = a;
            painelX = prefs.getFloat("p_x", a.x);
            painelY = prefs.getFloat("p_y", a.y);
        }
        return a;
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_CAMERA) {
            String us = prefs.getString("p_uri", null);
            Planta.Ambiente a = ambientePendente();
            if (us == null || a == null) return;
            Uri u = Uri.parse(us);
            if (res == RESULT_OK && Midia.tamanho(this, u) > 0) {
                Db.Foto f = novaFoto(a, u, prefs.getString("p_arq", null), prefs.getLong("p_ts", System.currentTimeMillis()), "camera");
                Db.get(this).inserir(f);
                Toast.makeText(this, "Foto salva em " + a.nome, Toast.LENGTH_SHORT).show();
            } else {
                Midia.apagar(this, u);
            }
            prefs.edit().remove("p_uri").apply();
            depoisDeSalvar(a);
        } else if (req == REQ_GALERIA) {
            Planta.Ambiente a = ambientePendente();
            if (res != RESULT_OK || data == null || a == null) return;
            List<Uri> origem = new ArrayList<>();
            if (data.getClipData() != null) {
                for (int k = 0; k < data.getClipData().getItemCount(); k++) origem.add(data.getClipData().getItemAt(k).getUri());
            } else if (data.getData() != null) origem.add(data.getData());
            if (origem.isEmpty()) return;
            Toast.makeText(this, "Importando " + Ui.plural(origem.size(), "foto", "fotos") + "…", Toast.LENGTH_SHORT).show();
            final float px = painelX, py = painelY;
            Ui.fundo.execute(() -> {
                int ok = 0;
                for (Uri src : origem) {
                    try {
                        long ts = Midia.dataDaFoto(this, src);
                        String arq = Midia.nomeArquivo(planta.id, a.nome, ts);
                        Uri u = Midia.importar(this, src, arq, ts);
                        Db.Foto f = novaFoto(a, u, arq, ts, "galeria");
                        f.x = px;
                        f.y = py;
                        Db.get(this).inserir(f);
                        ok++;
                    } catch (Exception ignored) { }
                }
                final int n = ok;
                Ui.main.post(() -> {
                    Toast.makeText(this, Ui.plural(n, "foto importada", "fotos importadas") + " em " + a.nome, Toast.LENGTH_LONG).show();
                    depoisDeSalvar(a);
                });
            });
        }
    }

    private Db.Foto novaFoto(Planta.Ambiente a, Uri u, String arq, long ts, String origem) {
        Db.Foto f = new Db.Foto();
        f.andar = planta.id;
        f.ambId = a.id;
        f.ambNome = a.nome;
        f.x = painelX;
        f.y = painelY;
        f.uri = u;
        f.arquivo = arq;
        f.ts = ts;
        f.origem = origem;
        return f;
    }

    private void depoisDeSalvar(Planta.Ambiente a) {
        atualizarMarcas();
        if (!cadastro) definirCadastro(true);
        plan.selecionar(a);
        if (painel != null && painel.isShowing()) atualizarPainel();
        else abrirPainel(a, painelX, painelY);
    }
}
