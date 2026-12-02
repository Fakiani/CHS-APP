# CHS Fotos

App Android para vincular fotos de obra aos ambientes da planta do CHS – Conjunto Hospitalar de Sorocaba (piloto: 1º andar).

## Como instalar
1. Abra a página **Releases** deste repositório no celular e baixe o arquivo `CHS-Fotos-0.1.N.apk` mais recente.
2. Toque no arquivo baixado e permita "instalar apps desconhecidos" quando o Android pedir.
3. Versões novas instalam por cima e mantêm as fotos cadastradas.

Requer Android 10 ou mais recente.

## Como usar
1. O app abre na planta. Arraste para mover, abra/feche os dedos para o zoom, dois toques aproximam.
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
- `app/src/main/assets/plantas/<andar>/` – blocos da planta (`t0`…`t3`), `planta.json` e `ambientes.json` (polígonos em pontos do PDF).
- `tools/` – scripts Python que geraram os blocos e os ambientes a partir do PDF (`seeds.py` tem os nomes e posições dos ambientes).
- O APK é compilado pelo GitHub Actions a cada push e publicado em Releases.
