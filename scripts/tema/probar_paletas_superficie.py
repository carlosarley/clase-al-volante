"""Cambia los tonos de superficie del tema (las 'cajas') para comparar paletas.
Uso: python probar_paletas_superficie.py menta|azul|gris
"""
import re
import sys
from pathlib import Path

p = Path(__file__).resolve().parents[2] / "app/src/main/java/com/carlostamayo/clasealvolante/ui/theme/Color.kt"
PALETAS = {
    # claro: variant, low, container, high, highest | oscuro: variant, low, container, high, highest
    "gris": (("E0E2EC", "F2F3FA", "ECEEF4", "E6E8EE", "E1E2E8"), ("43474E", "191C20", "1D2024", "282A2F", "33353A")),
    "menta": (("D3E8E3", "EFF9F7", "E7F6F3", "DFF2EE", "D5EEE8"), ("3A4A47", "16201F", "1A2524", "232F2E", "2C3938")),
    "azul": (("D9E2F2", "F1F5FE", "EAF0FC", "E3EBFA", "DAE5F8"), ("3D4658", "171C26", "1B212C", "242B38", "2E3544")),
}
claro, oscuro = PALETAS[sys.argv[1]]
s = p.read_text(encoding="utf-8")
inicio_oscuro = s.index("EsquemaOscuro")
partes = [s[:inicio_oscuro], s[inicio_oscuro:]]
for i, valores in enumerate([claro, oscuro]):
    t = partes[i]
    for nombre, v in zip(["surfaceVariant", "surfaceContainerLow", "surfaceContainer", "surfaceContainerHigh",
                          "surfaceContainerHighest"], valores):
        t, n = re.subn(rf"(\b{nombre} = Color\(0xFF)[0-9A-F]{{6}}(\))", rf"\g<1>{v}\2", t, count=1)
        assert n == 1, nombre
    partes[i] = t
p.write_text("".join(partes), encoding="utf-8")
print("paleta", sys.argv[1])
