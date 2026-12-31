#!/usr/bin/env python3
"""Monta o Meraki do iPhone em iphone/site, a partir do código do Android.

  python3 iphone/app/montar.py            copia, troca, compila e fecha o pacote
  python3 iphone/app/montar.py --conferir só copia e confere as trocas (rápido)
  python3 iphone/app/montar.py --aceitar  depois de conferir à mão: guarda as somas novas em somas.json
"""
import hashlib, json, os, pathlib, re, shutil, subprocess, sys
import xml.etree.ElementTree as ET
import trocas as T

aqui = pathlib.Path(__file__).resolve().parent; raiz = aqui.parent.parent
obra = aqui / "build/obra"; fonte = obra / "app/src/webMain"
aceitar = "--aceitar" in sys.argv
somas_arq = aqui / "somas.json"; somas = json.loads(somas_arq.read_text()) if somas_arq.exists() else {}
novas, problemas = {}, []

def parar(msg): sys.exit("PAROU: " + msg)
def soma(t): return hashlib.sha256(t.encode()).hexdigest()[:16]
def original(rel):
    p = raiz / rel
    if not p.is_file(): parar(f"o arquivo {rel} do Android não existe mais")
    return p.read_text()
def confere(nome, texto):
    novas[nome] = soma(texto)
    if not aceitar and somas.get(nome) != novas[nome]: problemas.append(nome)

def trocar(rel, s):
    for de, para in T.TROCAS.get(rel, []):
        n = s.count(de)
        if n != 1: parar(f"em {rel}, o trecho abaixo apareceu {n} vezes em vez de 1:\n{de}")
        s = s.replace(de, para)
    for i, (ini, fim, _, para) in enumerate(T.CORTES.get(rel, [])):
        # os cortes trabalham sobre o texto já com as trocas; o fim do arquivo é "<fim>"
        t = s + "<fim>"
        if t.count(ini) != 1: parar(f"em {rel}, o começo do corte apareceu {t.count(ini)} vezes em vez de 1:\n{ini}")
        a = t.index(ini); b = t.find(fim, a)
        if b < 0: parar(f"em {rel}, não achei o fim do corte:\n{fim}")
        confere(f"{rel} · corte {i + 1}: {ini.strip()[:60]}", t[a:b])
        s = (t[:a] + para + t[b:]).removesuffix("<fim>")
    return s

shutil.rmtree(fonte, ignore_errors=True)
usados = set()
for pasta in T.PASTAS:
    for p in sorted((raiz / pasta).rglob("*.kt")):
        rel = p.relative_to(raiz).as_posix()
        if rel in T.FORA or rel in T.INTEIROS: continue
        s = trocar(rel, original(rel)); usados.add(rel)
        d = fonte / "kotlin/android" / pathlib.Path(rel).parts[0] / pathlib.Path(rel).parent.name
        d.mkdir(parents=True, exist_ok=True); (d / p.name).write_text(s)
for rel in T.INTEIROS: confere(rel, original(rel))
for rel in set(T.TROCAS) | set(T.CORTES):
    if rel not in usados: parar(f"{rel} tem trocas, mas não foi copiado")
if aceitar:
    somas_arq.write_text(json.dumps(novas, indent=1, ensure_ascii=False) + "\n"); print("somas guardadas")
elif problemas:
    parar("isto mudou no Android e o iPhone tem uma versão própria. Confira cada um e depois rode com --aceitar:\n  " + "\n  ".join(problemas))

shutil.copytree(aqui / "src/kotlin", fonte / "kotlin/web")

# textos: só os que o código copiado usa
codigo = "\n".join(p.read_text() for p in (fonte / "kotlin").rglob("*.kt"))
quer = {k: set(re.findall(rf"\bR\.{k}\.(\w+)", codigo)) for k in ("string", "plurals")}
xml = ET.fromstring(original("app/src/main/res/values/strings.xml"))
def limpo(e):
    t = re.sub(r"\s+", " ", "".join(e.itertext())).strip()
    return re.sub(r"\\(.)", lambda m: "\n" if m[1] == "n" else m[1], t)
textos = {e.get("name"): limpo(e) for e in xml.iter("string")}
plurais = {e.get("name"): {i.get("quantity"): limpo(i) for i in e} for e in xml.iter("plurals")}
for k, (antes, agora) in T.TEXTOS.items():
    if textos.get(k) != antes: parar(f"o texto {k} mudou no Android. Era:\n{antes}\nAgora é:\n{textos.get(k)}")
    textos[k] = agora
textos.update(T.NOVOS)
falta = (quer["string"] - set(textos)) | (quer["plurals"] - set(plurais))
if falta: parar("textos que não existem: " + ", ".join(sorted(falta)))
k = lambda s: '"' + s.replace("\\", "\\\\").replace('"', '\\"').replace("\n", "\\n").replace("$", "\\$") + '"'
ns, np = sorted(quer["string"]), sorted(quer["plurals"])
gradle = original("app/build.gradle.kts")
versao = re.search(r'versionName = "([^"]+)"', gradle)[1]
build = subprocess.run(["git", "-C", raiz, "rev-list", "--count", "HEAD"], capture_output=True, text=True, check=True).stdout.strip()
(fonte / "kotlin/web/Gerado.kt").write_text("package app.meraki\n\nobject R {\n object string {\n" + "".join(f"  const val {n} = {i}\n" for i, n in enumerate(ns)) +
    " }\n object plurals {\n" + "".join(f"  const val {n} = {i}\n" for i, n in enumerate(np)) + " }\n}\n" +
    f'object BuildConfig {{ const val VERSION_NAME = "{versao}"; const val VERSION_CODE = {build} }}\n' +
    "val LETRAS_RESERVA = listOf(" + ", ".join(k(p.relative_to(aqui / "src/letras").as_posix()) for p in sorted((aqui / "src/letras").rglob("*.woff2"))) + ")\n" +
    "internal object Textos {\n private val s = arrayOf(\n" + "".join(f"  {k(textos[n])},\n" for n in ns) + " )\n private val um = arrayOf(\n" +
    "".join(f"  {k(plurais[n].get('one', plurais[n]['other']))},\n" for n in np) + " )\n private val varios = arrayOf(\n" + "".join(f"  {k(plurais[n]['other'])},\n" for n in np) +
    " )\n fun de(id: Int) = s[id]\n fun plural(id: Int, singular: Boolean) = if (singular) um[id] else varios[id]\n}\n")

(fonte / "resources").mkdir(parents=True)
(obra / "gradle/wrapper").mkdir(parents=True, exist_ok=True); (obra / "app").mkdir(exist_ok=True)
for a in ("build.gradle.kts", "settings.gradle.kts", "gradle.properties"): shutil.copy(aqui / a, obra / a)
shutil.copy(aqui / "app/build.gradle.kts", obra / "app"); shutil.copy(raiz / "gradlew", obra)
for p in (raiz / "gradle/wrapper").iterdir(): shutil.copy(p, obra / "gradle/wrapper")
print(f"{len(usados)} arquivos do Android, {len(ns)} textos, versão {versao} ({build})")
if aceitar or "--conferir" in sys.argv: sys.exit()

subprocess.run(["./gradlew", ":app:jsBrowserDistribution", ":app:wasmJsBrowserDistribution", "--console=plain", "-q"], cwd=obra, check=True)
import fechar
fechar.fechar(raiz, aqui, obra)
