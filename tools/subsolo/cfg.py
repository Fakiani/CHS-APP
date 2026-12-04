# Planta do Subsolo (Hospital Regional). A página do PDF tem rotação 270: todos os scripts
# trabalham nas coordenadas exibidas (já giradas), em pontos.
Z = 2                                   # pixels por ponto nas máscaras
X0, Y0, X1, Y1 = 600, 190, 2030, 1880   # recorte da planta (pt, coordenadas exibidas)
PT_M = 72 / 25.4 * 1000 / 100          # escala 1:100 -> 28,35 pt por metro
ENV = 14                                # raio (pt) do fechamento que define o contorno do prédio
