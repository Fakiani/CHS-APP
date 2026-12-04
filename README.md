# CHS Fotos

App Android para vincular fotos de obra aos ambientes da planta do CHS – Conjunto Hospitalar de Sorocaba.

Plantas no app (menu Pavimento › nome):
- **Subsolo › Hospital Regional** (87 ambientes)
- **Térreo › Ressonância magnética** (27 ambientes)
- **1º andar › Retaguarda** (138 ambientes)

## Como instalar
1. Abra a página **Releases** deste repositório no celular e baixe o arquivo `CHS-Fotos-0.1.N.apk` mais recente.
2. Toque no arquivo baixado e permita "instalar apps desconhecidos" quando o Android pedir.
3. Versões novas instalam por cima e mantêm as fotos cadastradas.

Requer Android 10 ou mais recente.

## Como usar
1. O app abre na última planta usada. Para trocar, toque no nome da planta no alto da tela e escolha o pavimento e depois o trecho. Arraste para mover, abra/feche os dedos para o zoom, dois toques aproximam.
2. Toque em **Ligar modo cadastro** e depois no ambiente onde você está. Tire uma ou várias fotos, ou escolha da galeria.
3. Desligue o modo cadastro, vá até o próximo ambiente e repita.
4. Em **Fotos**, as fotos ficam separadas por data e por ambiente: abrir, compartilhar (WhatsApp etc.) ou salvar um ZIP com uma pasta por ambiente (em Downloads/CHS Fotos).

Com o modo cadastro desligado, tocar num ambiente mostra o resumo de fotos e do checklist.

## Checklist / medição
- Cada item da medição pode estar em vários ambientes, com quantidade em cada um. O % do item é ponderado pelas quantidades (sem quantidade, os ambientes pesam igual).
- No checklist do ambiente, o % é lançado por uma barra de 0 a (100% − retenção). A retenção é configurável no menu (padrão 5%; com 0% a barra vai a 100%). Com o item no máximo, "Liberar retenção" leva aquele item naquele ambiente a 100%.
- Cada lançamento guarda data, % e observação opcional (histórico completo; toque e segure para apagar um lançamento).
- **Exportar medição (XLSX)**: abas Medição (por item: % acumulado anterior, do período e atual, e valores quando há preço), Por ambiente e Lançamentos. Salva em Downloads/CHS Fotos.
- **Cor da planta**: pinta os ambientes pelo avanço geral ou de um item.
- **Importar planilha (XLSX)**: aguardando o formato da planilha de medição. Por enquanto, itens de teste são cadastrados no app.
As fotos também ficam na galeria, no álbum **CHS Fotos**, com nomes do tipo `CHS_1andar_2026-12-02_143015_Quarto-121.jpg`.

## Estrutura
- `app/src/main/assets/plantas/<id>/` – blocos da planta (`t0`…`t3`), `planta.json` (nome, pavimento, ordem no menu) e `ambientes.json` (polígonos em pontos do PDF). O `<id>` (`1andar`, `terreo-rm`, `subsolo-hr`) é a chave gravada nas fotos e na medição: não renomear a pasta.
- `tools/` – scripts Python do 1º andar › Retaguarda (`seeds.py` tem os nomes e posições dos ambientes).
- `tools/terreo/` – scripts do Térreo › Ressonância magnética: `paredes.py` (máscara de paredes a partir dos vetores, com `cortes.py` para vãos e divisões sem parede) → `ambientes.py` (usa `sementes.py`) → `blocos.py`; `previa.py` gera a imagem de conferência. Rodar dentro de uma pasta de trabalho com `PYTHONPATH=tools/terreo`, passando o PDF da planta.
- `tools/subsolo/` – scripts do Subsolo › Hospital Regional (PDF com página girada 270°; tudo em coordenadas exibidas): `vetores.py <pdf>` → `paredes.py` (poché + alvenaria a construir + vãos fechados por linhas finas + `cortes.py`) → `ambientes.py` (contorno do prédio por fechamento com janelas; usa `sementes.py`) → `blocos.py <pdf>`; `previa.py <pdf> <png>` para conferir. `PYTHONPATH=tools/subsolo`.
- O APK é compilado pelo GitHub Actions a cada push e publicado em Releases.
