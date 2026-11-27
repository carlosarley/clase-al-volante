# Genera toda la narracion con la voz clonada de Carlos (VoiceStudio, perfil "Carlos Tamayo (clara)").
# Reanudable: salta las escenas que ya tienen wav. Luego deja voz/E##.mp3 + srt + duraciones.json listos para montar.py.
import json, base64, time, subprocess, re, os
import vs
BASE = "C:/Users/Carlos Tamayo/Documents/01 Proyectos IA/the-architect-app/the-architect/apps/clase-al-volante/tutorial"; OUT = BASE + "/voz-carlos/escenas"; PERFIL = "775602d1"
os.makedirs(OUT, exist_ok=True)
def sesion():
    for _ in range(120):
        try:
            s = vs.session(); vs.call(s, "check_health", {}); return s
        except Exception: time.sleep(5)
    raise SystemExit("VoiceStudio no responde")
def ts(t):
    ms=int(round(t*1000)); h,ms=divmod(ms,3600000); m,ms=divmod(ms,60000); s,ms=divmod(ms,1000)
    return f"{h:02}:{m:02}:{s:02},{ms:03}"
def dur(p): return float(subprocess.check_output(["ffprobe","-v","error","-show_entries","format=duration","-of","csv=p=0",p]))
nar = json.load(open(BASE + "/narracion.json", encoding="utf-8"))
sid = sesion()
for e in nar:
    raw = f"{OUT}/{e['id']}-raw.wav"
    if os.path.exists(raw): continue
    for intento in range(3):
        try:
            t0 = time.time()
            r = json.loads(vs.call(sid, "generate_speech", {"text": e["texto"], "language": "es", "profile_id": PERFIL, "format": "wav"}, timeout=3000))
            open(raw, "wb").write(base64.b64decode(r["wav_base64"]))
            print(e["id"], r["audio_duration_s"], "s en", round(time.time()-t0), "s", flush=True); break
        except Exception as ex:
            print(e["id"], "fallo", ex, flush=True); sid = sesion()
    else: raise SystemExit("fallo " + e["id"])
# cierre suave + mp3 + srt proporcional por oraciones
dl = json.load(open(BASE + "/voz/duraciones.json", encoding="utf-8")) if os.path.exists(BASE + "/voz/duraciones.json") else [{"id": e["id"], "texto": "", "segundos": 0} for e in nar]
for e in nar:
    raw = f"{OUT}/{e['id']}-raw.wav"; D = dur(raw)
    subprocess.run(["ffmpeg","-v","error","-y","-i",raw,"-af",f"afade=t=out:st={D-0.12:.3f}:d=0.12,apad=pad_dur=0.5,aecho=0.8:0.7:40|75:0.12|0.07,aresample=24000",
                    "-ac","1","-b:a","96k",f"{BASE}/voz/{e['id']}.mp3"], check=True)
    frases = [f for f in re.split(r"(?<=[.!?])\s+", e["texto"].strip()) if f]
    tot = sum(len(f) for f in frases); t = 0.05; hab = D - 0.1
    with open(f"{BASE}/voz/{e['id']}.srt", "w", encoding="utf-8") as f:
        for i, fr in enumerate(frases, 1):
            d = hab * len(fr) / tot; f.write(f"{i}\n{ts(t)} --> {ts(t+d)}\n{fr}\n\n"); t += d
    for x in dl:
        if x["id"] == e["id"]: x["texto"] = e["texto"]; x["segundos"] = round(dur(f"{BASE}/voz/{e['id']}.mp3"), 1)
json.dump(dl, open(BASE + "/voz/duraciones.json", "w", encoding="utf-8"), ensure_ascii=False, indent=1)
print("VOZ LISTA", flush=True)
