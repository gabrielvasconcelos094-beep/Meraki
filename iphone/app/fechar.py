"""Junta o pacote em iphone/site e escreve em sw.js a lista de arquivos de cada variante e uma versão tirada do conteúdo."""
import base64, hashlib, json, pathlib, shutil

DE_FORA = ("teste/",)  # a página do teste encerrado: publicada junto, mas não é do app

def fechar(raiz, aqui, obra):
    site = raiz / "iphone/site"
    guardada = [p for p in site.iterdir() if p.name + "/" in DE_FORA] if site.exists() else []
    for p in (site.iterdir() if site.exists() else []):
        if p in guardada: continue
        shutil.rmtree(p) if p.is_dir() else p.unlink()
    site.mkdir(exist_ok=True)
    for p in (aqui / "src/resources").iterdir(): shutil.copy(p, site)
    for t in ("js", "wasmJs"):
        de = obra / f"app/build/dist/{t}/productionExecutable"; (site / t).mkdir()
        for p in de.iterdir():
            if p.name == "app.js" or p.suffix == ".wasm" and p.name[0] in "0123456789abcdef" and len(p.name) > 16: shutil.copy(p, site / t)
    (site / "letras").mkdir()
    for p in (raiz / "designsystem/src/main/res/font").glob("*.ttf"): shutil.copy(p, site / "letras")
    shutil.copytree(aqui / "src/letras", site / "letras/reserva")

    arqs = sorted(p for p in site.rglob("*") if p.is_file() and p.name != "sw.js" and not p.relative_to(site).as_posix().startswith(DE_FORA))
    nome = lambda p: p.relative_to(site).as_posix()
    nomes = [nome(p) for p in arqs]
    app = min((n for n in nomes if n.startswith("wasmJs/") and n.endswith(".wasm")), key=lambda n: (site / n).stat().st_size)
    i = site / "index.html"; i.write_text(i.read_text().replace("__APP_WASM__", app))
    print("pacote", assinar(site, nomes), {t: sum((site / n).stat().st_size for n in nomes if n.startswith(t)) // 1024 for t in ("js/", "wasmJs/", "letras/")}, "KB; variante rápida:", app)

def assinar(site, nomes):
    """Põe em sw.js a versão e a soma de cada arquivo, já com index.html pronto."""
    soma = hashlib.sha256((site / "sw.js").read_bytes())
    for n in nomes: soma.update(n.encode() + (site / n).read_bytes())
    par = lambda n: ["./" if n == "index.html" else n, "sha256-" + base64.b64encode(hashlib.sha256((site / n).read_bytes()).digest()).decode()]
    lista = lambda ns: json.dumps([par(n) for n in ns])
    versao = soma.hexdigest()[:12]
    s = (site / "sw.js").read_text()
    for k, v in {"__VERSAO__": versao, "__COMUM__": lista(n for n in nomes if not n.startswith(("js/", "wasmJs/"))), "__JS__": lista(n for n in nomes if n.startswith("js/")), "__WASM__": lista(n for n in nomes if n.startswith("wasmJs/"))}.items(): s = s.replace(k, v)
    (site / "sw.js").write_text(s)
    return versao
