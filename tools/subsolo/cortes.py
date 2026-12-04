# Linhas extras (x0,y0,x1,y1 em pt, coordenadas exibidas): vãos sem porta e divisões sem parede.
CORTES = [
    (625, 1430, 625, 1600),     # Pronto socorro: entrada das ambulâncias (fecha o prédio)
    # Semi intensiva: portas dos sanitários/utilidades e do conforto médico
    (1205, 557, 1296, 557),     # banho masculino: parede de cima até a fachada
    (1217, 576, 1217, 607),     # banho masculino
    (1217, 624, 1217, 653),     # utilidades
    (1217, 657, 1217, 693),     # banho feminino
    (1006, 768, 1006, 806),     # sanitário conforto médico
    (1098, 736, 1098, 778),     # conforto médico
    # Paramentação e rampa de acesso à Semi intensiva
    (1152, 712, 1152, 840),     # paramentação x rampa (porta)
    (1100, 712, 1152, 712),     # rampa x circulação da Semi intensiva
    (1100, 942, 1152, 942),     # rampa x hall
    # Ortopedia / farmácia
    (1015, 1024, 1095, 1024), (1093, 1024, 1093, 1066), (1015, 1024, 1015, 1148), (1015, 1147, 1093, 1147),
    (1157, 1060, 1157, 1215),   # farmácia: vidro para a rampa
    (1158, 1076, 1195, 1076),   # farmácia: porta
    # Pronto socorro
    (789, 1398, 789, 1458), (683, 1456, 733, 1456),     # sala emergência (2 leitos)
    (790, 1300, 872, 1300),     # expurgo
    (788, 1295, 788, 1332), (752, 1324, 790, 1324),   # guarda de equipamentos (PS)
    (1068, 1240, 1068, 1585),   # salas do PS x circulação (portas dos consultórios, DML e porta dupla)
    (850, 1600, 1068, 1600),    # pronto socorro x enfermaria observação (sem parede)
    (1160, 1312, 1160, 1400),   # sanitários masculino e PCD
    (1157, 1528, 1157, 1600),   # circulação x corredor da URE Pediatria
    (1068, 1678, 1160, 1678),   # circulação x recepção (troca de piso)
    # Conforto médico
    (1268, 1678, 1268, 1714),   # recepção x conforto médico
    (1268, 1716, 1337, 1716),   # sala (2 computadores)
    (1337, 1676, 1337, 1832),
    (1393, 1716, 1432, 1716), (1436, 1715, 1436, 1832),  # quarto 3
    (1497, 1716, 1537, 1716), (1540, 1715, 1540, 1832),  # quarto 2
]
# Retângulos a apagar da máscara.
APAGAR = [
    (957, 841, 1095, 876),      # degraus da escada (linhas vermelhas paralelas)
]
