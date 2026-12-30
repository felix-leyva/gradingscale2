"""Fish Audio S3 Pro, one request per line. The key comes from FISH_API_KEY and is never printed."""
import hashlib
import json
import os
import subprocess
import urllib.error
import urllib.request

MODEL = "s3-pro"
# Library voices that Fish Audio lists as licensed (GET /model?licensed=true)
PAIRS = {"es": {
    # The default, the owner's choice: the teacher of pair B and the friend of pair C
    "BC": {"locale": "es-MX", "maestra": "69218ba5306849b6b519049cdaf759ae", "amigo": "49143b926e1043c491cfe386758d09a0"},
    "A": {"locale": "es-MX", "maestra": "db7db8ac290d4b3d8936127e632dbb7d", "amigo": "35baa16dda644e90b9fd5d199e3a7f91"},
    "B": {"locale": "es-MX", "maestra": "69218ba5306849b6b519049cdaf759ae", "amigo": "4baaa0cb25de4fe2b5ad3c3a1d43f842"},
    # Latin American: neutral teacher, Colombian friend
    "C": {"locale": "es-MX", "maestra": "dc8fa9b3b05d43028e8a4699389ccaa5", "amigo": "49143b926e1043c491cfe386758d09a0"},
    # Spain
    "D": {"locale": "es-ES", "maestra": "c14f0bb61ede464cad73ab2067cd7840", "amigo": "50430162ac80444da1bba4f9c4f0a75f"},
}, "en": {
    # Aubrey and Sean
    "BC": {"locale": "en-US", "maestra": "4ec0561c8ccb4580927973107c7f8c73", "amigo": "4af9620de1ee4195851925f89a75bb56"},
    "A": {"locale": "en-US", "maestra": "0b023c6e8e0545899f5989f7af04454b", "amigo": "287e785f5d0044d7a7af0a63213dbe83"},
}, "de": {
    # No German female voice is listed as licensed, so the teacher is a licensed English voice speaking German.
    # Aubrey and Thomas
    "BC": {"locale": "de-DE", "maestra": "4ec0561c8ccb4580927973107c7f8c73", "amigo": "2c96d68b356b422a8c7036e75a042112"},
    # Luminous Expressive Female and Sven Eifler
    "A": {"locale": "de-DE", "maestra": "57bdc0132f1d4e658a3e0f418d4d939d", "amigo": "09dec3bd3e1642ea873ea0855d09c3c1"},
}}


def request_audio(body):
    request = urllib.request.Request(
        "https://api.fish.audio/v1/tts", data=json.dumps(body).encode(), method="POST",
        headers={"Authorization": f"Bearer {os.environ['FISH_API_KEY']}", "Content-Type": "application/json", "model": MODEL})
    try:
        return urllib.request.urlopen(request, timeout=180).read()
    except urllib.error.HTTPError as error:
        raise SystemExit(f"Fish Audio error {error.code}: {error.read().decode(errors='replace')[:300]}")


def normalise(source, target):
    """Trims the silence at both ends and evens out the loudness of the two voices."""
    trim = "silenceremove=start_periods=1:start_threshold=-50dB:start_silence=0.05"
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", str(source), "-af",
                    f"{trim},areverse,{trim},areverse,loudnorm=I=-16:TP=-1.5:LRA=11", "-ar", "48000", "-ac", "1",
                    str(target)], check=True)


def synthesise(line, voice, locale, target):
    """Returns the billed bytes: none when this text, style and voice were generated before."""
    text = f"[{line['style']}] {line['text']}" if line.get("style") else line["text"]
    body = {"text": text, "reference_id": voice, "format": "wav", "sample_rate": 44100, "language": locale}
    stamp = target.with_suffix(".sha")
    digest = hashlib.sha256(json.dumps([MODEL, body], sort_keys=True).encode()).hexdigest()
    if target.exists() and stamp.exists() and stamp.read_text() == digest:
        return 0
    raw = target.with_suffix(".raw.wav")
    raw.write_bytes(request_audio(body))
    normalise(raw, target)
    raw.unlink()
    stamp.write_text(digest)
    return len(text.encode())


def speak(video, directory, pair):
    voices = PAIRS[video["language"].split("-")[0]][pair]
    directory.mkdir(parents=True, exist_ok=True)
    billed = sum(synthesise(line, voices[line["who"]], voices["locale"], directory / f"{line['id']}.wav")
                 for line in video["lines"])
    print(f"voices {pair}: {billed} bytes billed, about US$ {billed * 15 / 1e6:.4f}")
