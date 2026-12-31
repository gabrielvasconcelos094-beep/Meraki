#!/usr/bin/env python3
"""Roda os testes do modelo do Android sobre as peças da web (java.time, sorteio, coleções), em JavaScript, com o node.
Rodar depois de montar.py. Imprime também tabelas de datas e fusos, para comparar com o Java."""
import pathlib, re, shutil, subprocess, sys
aqui = pathlib.Path(__file__).resolve().parent; raiz = aqui.parent.parent
obra = aqui / "build/obra"; prova = aqui / "build/provas"; f = prova / "src/jsMain/kotlin"
shutil.rmtree(prova / "src", ignore_errors=True); f.mkdir(parents=True)
shutil.copytree(obra / "app/src/webMain/kotlin/android/core", f / "modelo")
for n in ("Base", "Texto", "Colecoes", "JavaTime", "Formato", "Chrono", "Conc", "Util"): shutil.copy(aqui / f"src/kotlin/{n}.kt", f)
fora = {"SoundTest.kt", "VolumeCurveTest.kt"}  # som: ainda não existe no iPhone
corpo = []
for p in sorted((raiz / "core/model/src/test/kotlin/app/meraki/core/model").glob("*.kt")):
    if p.name in fora: continue
    s = p.read_text().replace("import org.junit.Assert.*", "import kotlin.test.*").replace("import org.junit.Test", "import kotlin.test.Test"); (f / p.name).write_text(s)
    classe = None
    for c, t in re.findall(r"^class (\w+)|@Test\s+fun\s+(`[^`]+`|\w+)\s*\(", s, re.M):
        if c: classe = c
        else: corpo.append(f'    prova("{classe}.{t.strip("`")}") {{ app.meraki.core.model.{classe}().{t}() }}')
(f / "Rodar.kt").write_text('''import java.time.*
import java.time.format.*
import java.util.Locale
private var certas = 0; private var erradas = 0
private fun prova(n: String, f: () -> Unit) { try { f(); certas++ } catch (e: Throwable) { erradas++; println("FALHOU $n: ${e.message}\\n${e.stackTraceToString().take(700)}") } }
fun main() {
''' + "\n".join(corpo) + '''
    println("PROVAS certas=$certas erradas=$erradas")
    val pt = Locale.forLanguageTag("pt-BR")
    val fs = listOf("d/M", "dd/MM", "d/M/yyyy", "dd/MM/yyyy", "d/M/yy", "yyyy-MM-dd", "d 'de' MMMM", "MMMM", "MMMM yyyy", "EEEE", "d MMM", "d 'de' MMMM 'de' yyyy").map { DateTimeFormatter.ofPattern(it, pt) }
    for (i in 0 until 800 step 3) { val x = LocalDate.of(2025, 12, 30).plusDays(i.toLong()); println("D " + x + "|" + fs.joinToString("|") { x.format(it) } + "|" + x.dayOfWeek.getDisplayName(TextStyle.SHORT, pt) + "|" + x.dayOfWeek.getDisplayName(TextStyle.FULL, pt) + "|" + x.month.getDisplayName(TextStyle.FULL_STANDALONE, pt)) }
    for (id in listOf("America/Sao_Paulo", "America/New_York", "Europe/Lisbon", "Australia/Lord_Howe", "Asia/Kolkata", "America/Noronha")) { val f = ZoneId.of(id)
        for (y in listOf(2008, 2017, 2018, 2026)) for (dd in 0 until 365) for (h in listOf(0, 1, 2, 3)) { val l = LocalDate.of(y, 1, 1).plusDays(dd.toLong()).atTime(h, 30); val zz = l.atZone(f); val e = zz.toInstant().epochSecond
            val v = Instant.ofEpochSecond(e + 1800).atZone(f); println("Z $id ${l.toLocalDate()}T${l.toLocalTime()} $e ${v.toLocalDate()} ${v.hour}:${v.minute}") } }
}
''')
(prova / "settings.gradle.kts").write_text((aqui / "settings.gradle.kts").read_text().replace('include(":app")', ""))
shutil.copy(aqui / "gradle.properties", prova)
(prova / "build.gradle.kts").write_text('''plugins { id("org.jetbrains.kotlin.multiplatform") version "2.5.0"; id("org.jetbrains.kotlin.plugin.serialization") version "2.5.0" }
kotlin { compilerOptions { freeCompilerArgs.add("-Xallow-kotlin-package") }
    js { outputModuleName = "provas"; useCommonJs(); nodejs(); binaries.executable() }
    sourceSets { val jsMain by getting { dependencies { implementation(kotlin("test")); implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0") } } } }
''')
subprocess.run([str(obra / "gradlew"), "-p", str(prova), "jsProductionExecutableCompileSync", "--console=plain", "-q"], cwd=prova, check=True)
js = next(p for p in (prova / "build").rglob("provas.js") if "productionExecutable" in str(p))
r = subprocess.run(["node", str(js)], capture_output=True, text=True); (prova / "saida.txt").write_text(r.stdout)
print("\n".join(l for l in r.stdout.splitlines() if l[:2] not in ("D ", "Z "))); print(r.stderr[-1500:])
sys.exit(0 if "erradas=0" in r.stdout else 1)
