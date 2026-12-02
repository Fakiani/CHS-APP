# Linhas extras (x0,y0,x1,y1 em pt do PDF): vãos sem porta, divisões sem parede e fechamento do recorte.
CORTES = [
    (1965, 500, 2245, 500),     # recepção: fecha perto da porta de entrada (a planta continua para cima)
    (2025, 1410, 2170, 1410),   # sala de espera: fecha na linha de interrupção (a planta continua para baixo)
    (1778, 995, 1978, 995),     # pé da escada x hall
    (1970, 718, 2242, 718),     # recepção x sala de espera (onde o prédio alarga)
    (577, 1100, 577, 1290),     # ressonância: janela a demolir na parede externa
    (600, 1371, 660, 1371),     # ressonância: vão a demolir na parede de baixo
    (1969, 740, 1969, 995),     # parede direita da escada (linha interrompida no desenho)
    (1974, 990, 1974, 1115),    # hall (escada e elevadores) x sala de espera
    # divisões sem parede (aproximadas)
    (2228, 1145, 2515, 1145),   # observação (leitos) x posto de serviço
]
# Retângulos (x0,y0,x1,y1) a apagar da máscara (ex.: degraus da escada, que viram "parede" por serem paralelos).
APAGAR = [
    (1786, 742, 1966, 992),     # degraus e corrimão da escada
]
