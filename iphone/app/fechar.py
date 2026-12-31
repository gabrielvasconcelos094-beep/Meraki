"""Junta o pacote em iphone/site e escreve em sw.js a lista de arquivos de cada variante e uma versão tirada do conteúdo."""
import hashlib, json, pathlib, shutil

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
    soma = hashlib.sha256()
    for p in arqs + [site / "sw.js"]: soma.update(nome(p).encode() + p.read_bytes())
    nomes = [nome(p) for p in arqs]
    comum = ["./"] + [n for n in nomes if not n.startswith(("js/", "wasmJs/")) and n != "index.html"]
    var = lambda t: json.dumps([n for n in nomes if n.startswith(t + "/")])
    app = min((n for n in nomes if n.startswith("wasmJs/") and n.endswith(".wasm")), key=lambda n: (site / n).stat().st_size)
    versao = soma.hexdigest()[:12]
    (site / "sw.js").write_text((site / "sw.js").read_text().replace("__VERSAO__", versao).replace("__COMUM__", json.dumps(comum)).replace("__JS__", var("js")).replace("__WASM__", var("wasmJs")))
    i = site / "index.html"; i.write_text(i.read_text().replace("__APP_WASM__", app))
    print("pacote", versao, {t: sum((site / n).stat().st_size for n in nomes if n.startswith(t)) // 1024 for t in ("js/", "wasmJs/", "letras/")}, "KB; variante rápida:", app)
