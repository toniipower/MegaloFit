"""
Genera app/src/main/assets/exercises_wger.json a partir de la API pública de wger (https://wger.de).

Se queda solo con los ejercicios que tienen traducción al español, los limpia (HTML, mayúsculas,
nombres en inglés, duplicados), los asigna a los grupos musculares de MegaloFit y guarda el
crédito de cada uno, porque la mayoría tienen licencia CC-BY-SA.

Uso (desde la raíz del repo):
    python tools/import_wger.py                 # descarga de la API
    python tools/import_wger.py --cache x.json  # usa/guarda una copia local de la respuesta

Es la "fuente de verdad" del catálogo ampliado: si quieres cambiar una regla, cámbiala aquí y
vuelve a ejecutarlo, en lugar de editar el JSON a mano.
"""
import argparse
import html
import json
import os
import re
import sys
import unicodedata
import urllib.request

API = "https://wger.de/api/v2/exerciseinfo/?limit=200"
SPANISH = 4
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "app", "src", "main", "assets")
BASE = os.path.join(ASSETS, "exercises.json")
OUT = os.path.join(ASSETS, "exercises_wger.json")
MAX_DESCRIPTION = 700

# --- Descarga ---------------------------------------------------------------------------------

def fetch(cache):
    if cache and os.path.exists(cache):
        with open(cache, encoding="utf-8") as f:
            return json.load(f)
    out, url = [], API
    while url:
        req = urllib.request.Request(url, headers={"User-Agent": "megalofit-catalog-import"})
        with urllib.request.urlopen(req) as r:
            page = json.load(r)
        out += page["results"]
        url = page["next"]
    if cache:
        with open(cache, "w", encoding="utf-8") as f:
            json.dump(out, f, ensure_ascii=False)
    return out

# --- Limpieza ---------------------------------------------------------------------------------

def fold(s):
    """Minúsculas, sin tildes ni signos: para comparar nombres."""
    s = unicodedata.normalize("NFD", s)
    s = "".join(c for c in s if unicodedata.category(c) != "Mn").lower()
    return re.sub(r"[^a-z0-9ñ]+", " ", s).strip()

def clean_text(raw):
    s = re.sub(r"<\s*(br|/p|/li)\s*/?>", "\n", raw or "", flags=re.I)
    s = re.sub(r"<li[^>]*>", "• ", s, flags=re.I)
    s = re.sub(r"<[^>]+>", "", s)
    s = html.unescape(s).replace(" ", " ")
    lines = [re.sub(r"[ \t]+", " ", l).strip() for l in s.splitlines()]
    s = "\n".join(l for l in lines if l)
    if len(s) > MAX_DESCRIPTION:
        cut = s[:MAX_DESCRIPTION]
        end = max(cut.rfind(". "), cut.rfind(".\n"))
        s = (cut[: end + 1] if end > MAX_DESCRIPTION // 2 else cut.rstrip() + "…")
    return s

# Palabras que se dejan como están (siglas, nombres propios, términos que se escriben así).
KEEP_CASE = {"TRX", "Z", "SZ", "EZ", "T", "V", "W", "Y", "L", "Scott", "Arnold", "Jefferson",
             "Pallof", "Zercher", "Bulgaria", "Copenhague", "Larsen", "Spoto", "Pendlay", "Yates",
             "Kroc", "Tate", "JM", "Svend", "Rumana", "Rumano", "Turco", "Turca"}

def sentence_case(name):
    name = re.sub(r"\s+", " ", name).strip().strip(".")
    words = name.split(" ")
    out = []
    for i, w in enumerate(words):
        core = w.strip("()\"'„“”-")
        if i == 0:
            out.append(w[:1].upper() + w[1:])
        elif core in KEEP_CASE or (len(core) > 1 and core.isupper()):
            out.append(w)
        else:
            out.append(w.lower())
    return " ".join(out)

# Si el nombre contiene alguna de estas palabras sueltas, casi seguro que está en inglés.
ENGLISH = set("""
with the and on of to for up down raise raises pushup pushups push-up push-ups squat squats lunge
lunges hold stretch walk walking crawl through standing seated single arm arms leg legs side reverse
front high low over under hip knee jump jumps pull pulls row rows fly flys flyes extension curls
bar barbell dumbbell dumbbells cable band kettlebell bench incline decline floor wall chair box
alternating alternate rotation twist twists kick kicks bridge glute calf toe toes shoulder chest
back press presses deadlift lift lying grip close wide narrow overhead behind neck one two hand
hands around clean jerk snatch thrusters burpees climbers mountain jacks jumping sit-up sit-ups
""".split())
# ...salvo estas, que en español también se usan tal cual.
SPANISH_OK = {"press", "curl", "burpees", "jumping", "jacks", "snatch", "clean", "jerk"}
SPANISH_HINT = re.compile(r"[áéíóúñ¿¡]|\b(de|con|en|del|la|el|los|las|al|y|a|sobre|para|sentado|"
                          r"tumbado|de pie|inclinado|mancuernas?|barra|polea|máquina|banco)\b", re.I)

def looks_english(name, english_name):
    words = {w for w in re.findall(r"[a-z\-]+", name.lower())}
    hits = (words & ENGLISH) - SPANISH_OK
    if english_name and fold(name) == fold(english_name) and not SPANISH_HINT.search(name):
        return True
    return bool(hits) and not SPANISH_HINT.search(name)

# --- Correcciones a mano ---------------------------------------------------------------------

# Nombres en inglés que en los gimnasios se usan tal cual (o con una traducción clara).
RESCUE = {
    "Burpees": "Burpees", "Superman": "Superman", "Thruster": "Thruster", "Muscle-up": "Muscle-up",
    "Good morning": "Buenos días (good morning)", "Bird dog": "Bird dog", "L-Sit": "L-sit",
    "Dragon flag": "Dragon flag", "Hollow hold": "Hollow hold", "Pallof press": "Pallof press",
    "Devil's press": "Devil's press", "JM press": "JM press", "Patadas traseras": "Patadas traseras",
    "Front lever agrupado": "Front lever agrupado", "Hindu pushups": "Flexiones hindúes",
    "Wall angels": "Ángeles en la pared", "Sleeper stretch": "Estiramiento del durmiente",
    "Hip hinge": "Bisagra de cadera", "Kettlebell swings": "Kettlebell swing",
    "Dragon squat": "Sentadilla dragón", "Hip airplane": "Avión de cadera",
}

# No son ejercicios, o son demasiado vagos para un catálogo.
DROP = {"meditacion guiada o libre", "ice scream maker", "ejercicios contra la pared", "espalda alta",
        "codo unilateral polea alta"}

# Grupo muscular decidido a mano cuando las reglas de abajo se equivocan.
GROUP = {
    "Espalda": ["dominadas australianas (remo invertido)", "jalon mentzer", "dominadas en agarre neutro o remo trx",
                "remo con mancuernas en supinacion desde parada muerta",
                "jalon al pecho con agarre estrecho para biceps", "remo invertido"],
    "Hombros": ["clean and press con doble kettlebell", "elevaciones de brazos (t/y/i)", "flexiones de pica",
                "sostenimiento lateral isometrico"],
    "Pecho": ["flexiones en trx", "flexion a tres puntos al ancho de los hombros", "flexion sobre los dedos",
              "flexiones de rodillas", "flexiones hindues"],
    "Tríceps": ["inmersiones de banco en el piso"],
    "Piernas": ["curl de isquiotibiales en el suelo con discos deslizantes", "sentadilla frontal",
                "sentadilla dragon"],
    "Glúteos": ["caminata lateral", "elevacion de cadera tumbado", "puente con propio peso",
                "puente de gluteos con press a un brazo", "avion de cadera"],
    "Core": ["bird dog", "hollow hold", "dragon flag", "l sit", "pallof press"],
    "Movilidad": ["patada de escorpion", "libro abierto", "dislocaciones de hombro", "tocar los dedos del pie",
                  "pancake de pie", "buenos dias de pie con apertura (pancake)", "angeles en la pared",
                  "bisagra de cadera", "buenos dias sentado con apertura (pancake)"],
}
GROUP_BY_NAME = {k: g for g, names in GROUP.items() for k in names}

# Lado derecho / izquierdo: un solo ejercicio (ya se hace con los dos lados).

SIDE = re.compile(r"\s*,?\s*(pierna\s+)?\b(derech[oa]|izquierd[oa])\b|\s*\((sentido )?(anti)?horario\)", re.I)

def tidy_name(name):
    name = re.sub(r"\s+HD$", "", name)
    name = SIDE.sub("", name)
    return re.sub(r"\s+", " ", name).strip(" ,")

# --- Grupos musculares y material -------------------------------------------------------------

STRETCH = re.compile(r"estiramiento|estirar|movilidad|movilizaci|rotaci[oó]n de (cadera|hombros?|tobillo|cabeza)|"
                     r"foam roller|postura de|postura del|c[ií]rculos (de|con) (cuello|brazos?|los brazos)|"
                     r"medios c[ií]rculos|cuello|cervical|balanceos? de pierna", re.I)
FOREARM = re.compile(r"mu[ñn]eca|antebrazo|agarre$|fortalecedor de agarre|pellizco|suspensi[oó]n|regleta|multipresas", re.I)
GLUTE_NAME = re.compile(r"gl[uú]te|hip thrust|puente|patada de burro|abducci", re.I)
TRICEPS_NAME = re.compile(r"tr[ií]ceps|fondos|press franc[eé]s|patada|extensi[oó]n", re.I)
BICEPS_NAME = re.compile(r"b[ií]ceps|curl|martillo", re.I)

def muscle_group(e, name):
    if fold(name) in {fold(k) for k in GROUP_BY_NAME}:
        return next(g for k, g in GROUP_BY_NAME.items() if fold(k) == fold(name))
    if FOREARM.search(name):
        return "Antebrazo"
    if STRETCH.search(name):
        return "Movilidad"
    cat = e["category"]["name"]
    muscles = {(m["name_en"] or m["name"]) for m in e["muscles"]}
    if cat == "Chest":
        return "Pecho"
    if cat == "Back":
        return "Espalda"
    if cat == "Shoulders":
        return "Hombros"
    if cat == "Abs":
        return "Core"
    if cat == "Cardio":
        return "Cardio"
    if cat == "Calves":
        return "Piernas"
    if cat == "Legs":
        only_glutes = "Glutes" in muscles and not muscles & {"Quads", "Hamstrings"}
        return "Glúteos" if only_glutes or GLUTE_NAME.search(name) else "Piernas"
    if cat == "Arms":
        if "Triceps" in muscles and not muscles & {"Biceps", "Brachialis"}:
            return "Tríceps"
        if muscles & {"Biceps", "Brachialis"}:
            return "Bíceps"
        if TRICEPS_NAME.search(name):
            return "Tríceps"
        return "Bíceps" if BICEPS_NAME.search(name) else "Brazos"
    return None

# De más a menos específico: si un ejercicio usa barra y banco, el material es "Barra".
EQUIPMENT = [
    ("Barbell", "Barra"),
    ("SZ-Bar", "Barra Z"),
    ("Dumbbell", "Mancuernas"),
    ("Kettlebell", "Kettlebell"),
    ("Cable machine", "Polea"),
    ("Resistance band", "Banda elástica"),
    ("Pull-up bar", "Barra fija"),
    ("Swiss Ball", "Fitball"),
    ("Incline bench", "Banco"),
    ("Bench", "Banco"),
    ("Gym mat", "Esterilla"),
]

def equipment(e, name):
    names = {q["name"] for q in e["equipment"]}
    for key, label in EQUIPMENT:
        if key in names:
            return label
    if re.search(r"m[aá]quina|prensa", name, re.I):
        return "Máquina"
    return "Peso corporal"

# --- Principal --------------------------------------------------------------------------------

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--cache")
    ap.add_argument("--report", action="store_true", help="lista lo descartado y por qué")
    args = ap.parse_args()
    sys.stdout.reconfigure(encoding="utf-8")

    with open(BASE, encoding="utf-8") as f:
        seen = {fold(x["name"]) for x in json.load(f)}

    result, dropped = [], []
    for e in sorted(fetch(args.cache), key=lambda e: e["id"]):
        es = next((t for t in e["translations"] if t["language"] == SPANISH), None)
        if not es:
            continue
        en = next((t for t in e["translations"] if t["language"] == 2), None)
        name = tidy_name(sentence_case(es["name"]))
        if name in RESCUE:
            name = RESCUE[name]
        elif len(name) < 3 or looks_english(name, en and en["name"]):
            dropped.append(("inglés", name))
            continue
        key = fold(name)
        if key in {fold(d) for d in DROP}:
            dropped.append(("no es un ejercicio", name))
            continue
        if key in seen:
            dropped.append(("repetido", name))
            continue
        group = muscle_group(e, name)
        if group is None:
            dropped.append(("sin grupo", name))
            continue
        seen.add(key)
        author = (es.get("license_author") or "").strip()
        # Sin emails (dato personal) ni cuentas genéricas: entonces el crédito queda en "wger.de".
        if "@" in author or fold(author) in ("wger", "wger de", "admin"):
            author = ""
        license_name = {1: "CC-BY-SA 3.0", 2: "CC-BY-SA 4.0", 3: "CC0"}.get(es.get("license"), "")
        result.append({
            "name": name,
            "muscle": group,
            "equipment": equipment(e, name),
            "description": clean_text(es["description"]),
            "credit": "wger.de" + (f" · {author}" if author else "") + (f" · {license_name}" if license_name else ""),
        })

    result.sort(key=lambda x: (x["muscle"], fold(x["name"])))
    with open(OUT, "w", encoding="utf-8", newline="\n") as f:
        f.write("[\n")
        f.write(",\n".join("  " + json.dumps(x, ensure_ascii=False) for x in result))
        f.write("\n]\n")

    print(f"{len(result)} ejercicios → {os.path.relpath(OUT, ROOT)} ({len(dropped)} descartados)")
    if args.report:
        for why, name in dropped:
            print(f"  [{why}] {name}")

if __name__ == "__main__":
    main()
