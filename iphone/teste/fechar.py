"""Escreve em sw.js a lista de arquivos de cada variante e uma versão tirada do conteúdo."""
import hashlib, json, pathlib, sys
site = pathlib.Path(sys.argv[1])
arqs = sorted(p for p in site.rglob("*") if p.is_file() and p.name != "sw.js")
soma = hashlib.sha256()
for p in arqs + [site / "sw.js"]: soma.update(p.name.encode() + p.read_bytes())
nomes = [p.relative_to(site).as_posix() for p in arqs]
var = lambda t: [n for n in nomes if n.startswith(t + "/")]
comum = ["./"] + [n for n in nomes if not n.startswith(("js/", "wasmJs/")) and n != "index.html"]
grande = [n for n in var("wasmJs") if n.endswith(".wasm")]
app = min(grande, key=lambda n: (site / n).stat().st_size)
sw = (site / "sw.js").read_text().replace("__VERSAO__", soma.hexdigest()[:12]).replace("__COMUM__", json.dumps(comum)).replace("__JS__", json.dumps(var("js"))).replace("__WASM__", json.dumps(var("wasmJs")))
(site / "sw.js").write_text(sw)
i = site / "index.html"; i.write_text(i.read_text().replace("__APP_WASM__", app))
print("versão", soma.hexdigest()[:12], "tamanho", sum(p.stat().st_size for p in arqs) // 1024, "KB")
