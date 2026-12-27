"""Fetches every research source listed in tools/sources_manifest.json.

Saves only compact, human-readable extracts plus a fetch log (no full HTML is stored
in the repository). Usage: python tools/fetch_sources.py

Notes
- Wikipedia is queried through the REST summary endpoint (plain-text extract + revision).
- Other pages are fetched as HTML and reduced to keyword-matching sentences.
- Re-running overwrites extracts and the fetch log; the manifest stays the source of truth.
- Some sites may throttle or block automated access; failed sources are reported in
  sources/fetch-log.json with status != "ok" and must NOT be cited as verified.
"""
from __future__ import annotations

import hashlib
import html
import json
import pathlib
import re
import sys
import time
from datetime import datetime, timezone

import requests

HERE = pathlib.Path(__file__).resolve().parent
BASE = HERE.parent
MANIFEST = json.loads((HERE / "sources_manifest.json").read_text(encoding="utf-8"))
OUT_DIR = BASE / "sources" / "extracts"
OUT_DIR.mkdir(parents=True, exist_ok=True)
LOG_PATH = BASE / "sources" / "fetch-log.json"

UA = "LazyKingdomsResearch/1.0 (research notes for an open-source game design doc; https://github.com/niQzaz/LazyKingdomsJava)"
DEFAULT_KEYWORDS = [k.lower() for k in MANIFEST["defaultKeywords"]]

strip_scripts = re.compile(r"<(script|style|noscript|svg|head)[^>]*>.*?</\1>", re.I | re.S)
strip_comments = re.compile(r"<!--.*?-->", re.S)
strip_tags = re.compile(r"<[^>]+>")
meta_desc = re.compile(r'<meta[^>]+name=["\']description["\'][^>]+content=["\'](.*?)["\']', re.I | re.S)
title_tag = re.compile(r"<title[^>]*>(.*?)</title>", re.I | re.S)
sentence_split = re.compile(r"(?<=[.!?])\s+")


def clean_html(raw: str) -> tuple[str, str, str]:
    title = ""
    m = title_tag.search(raw)
    if m:
        title = html.unescape(strip_tags.sub("", m.group(1))).strip()
    desc = ""
    m = meta_desc.search(raw)
    if m:
        desc = html.unescape(m.group(1)).strip()
    text = strip_comments.sub(" ", raw)
    text = strip_scripts.sub(" ", text)
    text = strip_tags.sub(" ", text)
    text = html.unescape(text)
    text = re.sub(r"[ \t\r\f\v]+", " ", text)
    text = re.sub(r"\n\s*\n+", "\n", text)
    return title, desc, text


def keyword_passages(text: str, keywords: list[str], limit: int = 20) -> list[str]:
    chunks = [c.strip() for c in re.split(r"\n+", text) if c.strip()]
    passages = []
    seen = set()
    for chunk in chunks:
        if len(chunk) > 12000:
            parts = sentence_split.split(chunk)
        else:
            parts = [chunk]
        for part in parts:
            low = part.lower()
            if not any(k in low for k in keywords):
                continue
            # split long lines into individual sentences to stay compact
            sents = sentence_split.split(part) if len(part) > 320 else [part]
            for s in sents:
                s = s.strip()
                low_s = s.lower()
                if not any(k in low_s for k in keywords):
                    continue
                if len(s) < 35 or len(s) > 650:
                    continue
                key = s[:120].lower()
                if key in seen:
                    continue
                seen.add(key)
                passages.append(s)
                if len(passages) >= limit:
                    return passages
    return passages


def fetch(url: str, tries: int = 3) -> tuple[int | None, bytes | None, str]:
    last_err = ""
    for attempt in range(tries):
        try:
            r = requests.get(url, headers={"User-Agent": UA, "Accept-Language": "en-US,en;q=0.8"}, timeout=35)
            if r.status_code == 429:
                last_err = "HTTP 429"
                time.sleep(6 + attempt * 6)
                continue
            if r.status_code >= 500:
                last_err = f"HTTP {r.status_code}"
                time.sleep(2 + attempt * 2)
                continue
            return r.status_code, r.content, ""
        except Exception as exc:  # noqa: BLE001 - log the failure, keep the batch running
            last_err = f"{type(exc).__name__}: {str(exc)[:120]}"
            time.sleep(2)
    return None, None, last_err


def safe_print(text: str) -> None:
    print(text.encode("ascii", "replace").decode("ascii"))


def main() -> int:
    log = []
    for idx, src in enumerate(MANIFEST["sources"]):
        sid = src["id"]
        if src["type"] == "wiki":
            page = src["page"].replace(" ", "_")
            url = "https://en.wikipedia.org/api/rest_v1/page/summary/" + requests.utils.quote(page, safe="")
            keywords = [k.lower() for k in src.get("keywords", [])]
        else:
            url = src["url"]
            keywords = [k.lower() for k in src.get("keywords", [])]
        entry = {
            "id": sid, "topic": src["topic"], "evidence": src["evidence"],
            "source_type": "wikipedia" if src["type"] == "wiki" else "web",
            "url": url, "fetched_at": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
            "status": "error", "http_status": None, "bytes": 0, "sha256": None,
            "extract_file": None, "extract_chars": 0, "title": src.get("title") or src["topic"],
        }
        status, body, err = fetch(url)
        entry["http_status"] = status
        if status != 200 or body is None:
            entry["error"] = err or f"HTTP {status}"
            log.append(entry)
            safe_print(f"{sid} FAIL {entry['error']} {url}")
            time.sleep(0.3)
            continue
        entry["bytes"] = len(body)
        entry["sha256"] = hashlib.sha256(body).hexdigest()[:16]
        try:
            if src["type"] == "wiki":
                data = json.loads(body.decode("utf-8"))
                if data.get("type") == "disambiguation":
                    entry["error"] = "disambiguation page"
                    log.append(entry)
                    safe_print(f"{sid} FAIL disambiguation {src['page']}")
                    time.sleep(0.4)
                    continue
                title = data.get("title", src["page"])
                extract = data.get("extract", "")
                rev = data.get("revision")
                lines = [
                    f"SOURCE {sid} | Wikipedia REST summary | evidence B | fetched {entry['fetched_at']}",
                    f"TITLE: {title}",
                    f"PAGE: {data.get('content_urls', {}).get('desktop', {}).get('page', url)}",
                    f"REVISION: {rev}" if rev else "",
                    "",
                    extract,
                ]
                text_out = "\n".join(lines).strip() + "\n"
                entry["title"] = title
                unique_keys = []
                extra = [k for k in src.get("keywords", []) if k.lower() not in DEFAULT_KEYWORDS]
                if extra:
                    for s in sentence_split.split(extract):
                        if any(k in s.lower() for k in extra):
                            unique_keys.append(s.strip())
                    if unique_keys:
                        text_out += "\nKEYWORD SENTENCES (curated keywords):\n- " + "\n- ".join(unique_keys[:8]) + "\n"
            else:
                raw = body.decode("utf-8", errors="replace")
                title, desc, text = clean_html(raw)
                kws = keywords or DEFAULT_KEYWORDS
                passages = keyword_passages(text, kws, limit=22)
                lines = [
                    f"SOURCE {sid} | web page | evidence {src['evidence']} | fetched {entry['fetched_at']}",
                    f"TITLE: {title or src['topic']}",
                    f"URL: {url}",
                    f"META: {desc}" if desc else "",
                    "",
                    "KEYWORD PASSAGES:",
                ]
                if passages:
                    lines += [f"- {p}" for p in passages]
                else:
                    lines.append("- (no keyword passages; page text is short or script-driven)")
                    snippet = re.sub(r"\s+", " ", text)[:1200]
                    lines += ["", "TEXT SNIPPET:", snippet]
                text_out = "\n".join(lines).strip() + "\n"
                entry["title"] = title or src["topic"]
            out_path = OUT_DIR / f"{sid}.txt"
            out_path.write_text(text_out, encoding="utf-8", newline="\n")
            entry["extract_file"] = f"sources/extracts/{sid}.txt"
            entry["extract_chars"] = len(text_out)
            entry["status"] = "ok"
        except Exception as exc:  # noqa: BLE001
            entry["error"] = f"parse: {type(exc).__name__}: {str(exc)[:100]}"
        log.append(entry)
        flag = "ok" if entry["status"] == "ok" else "FAIL " + entry.get("error", "")
        safe_print(f"{sid} {flag} chars={entry['extract_chars']} {entry['title'][:70]}")
        time.sleep(0.6 if src["type"] == "wiki" else 0.3)

    LOG_PATH.write_text(json.dumps({
        "schemaVersion": 1,
        "fetched_at": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "total": len(log), "ok": sum(1 for e in log if e["status"] == "ok"),
        "requests": log,
    }, ensure_ascii=False, indent=1) + "\n", encoding="utf-8", newline="\n")
    ok = sum(1 for e in log if e["status"] == "ok")
    print(f"TOTAL {len(log)} OK {ok} FAIL {len(log) - ok}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
