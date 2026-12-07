#!/usr/bin/env python3
"""Export UI copy and unresolved candidates for review; never rewrite application code."""
import argparse
from collections import Counter, defaultdict
import json
from pathlib import Path
import re
import subprocess
import xml.etree.ElementTree as ET
from xml.parsers import expat

ROOT = Path(__file__).resolve().parents[1]
MAIN = "app/src/main/"
UI = set("""Text JoeyRow JoeyOption PopupTitle PopupNote PromptText Hint PanelInfo
PanelChoice JoeyButton PageChip TabChip SectionLabel GroupLabel InfoRow StepRow
SetupHeading SetupBody SetupSmall JoeyToast EmptyLine DeviceNote PageHeader
ControllerTextField ActionCard RowHeading RoomsEmpty NetOption ChoicePopup
setContentTitle setContentText NotificationChannel""".split())
INTERNAL = set("""Log JLog log println print fprintf printf snprintf getenv strcmp
startsWith endsWith getSharedPreferences getStringExtra putExtra getBooleanExtra
getIntExtra optString optInt optBoolean getProperty getIdentifier setClassName
addCategory setAction setType loadLibrary Suppress Regex""".split())
UI_FIELDS = {"contentDescription", "stateDescription", "paneTitle", "hintEnd"}
XML_FIELDS = {
    "text", "label", "title", "hint", "summary", "summaryOn", "summaryOff",
    "contentDescription", "description", "tooltipText", "dialogTitle", "dialogMessage",
    "positiveButtonText", "negativeButtonText", "textOn", "textOff",
}
ANDROID_NS = "http://schemas.android.com/apk/res/android}"

TOKEN = re.compile(
    r'(?P<line>//[^\n]*)|(?P<block>/\*)|(?P<triple>""")|(?P<quote>")|'
    r"(?P<char>'(?:\\.|[^'\\\n])')|(?P<name>[A-Za-z_]\w*)|(?P<other>\S)"
)


def end_block(text, start):
    depth = 1
    pos = start + 2
    while depth and (match := re.search(r"/\*|\*/", text[pos:])):
        depth += 1 if match[0] == "/*" else -1
        pos += match.end()
    return pos if depth == 0 else len(text)


def end_string(text, start, triple=False):
    marker = '"""' if triple else '"'
    pos = start + len(marker)
    while pos < len(text):
        if text.startswith(marker, pos):
            return pos + len(marker)
        if not triple and text[pos] == "\\":
            pos += 2
            continue
        if text.startswith("${", pos):
            pos = end_template(text, pos + 2)
        else:
            pos += 1
    return len(text)


def end_template(text, pos):
    depth = 1
    while pos < len(text) and depth:
        if text.startswith('"""', pos):
            pos = end_string(text, pos, triple=True)
        elif text[pos] == '"':
            pos = end_string(text, pos)
        elif text.startswith("/*", pos):
            pos = end_block(text, pos)
        elif text.startswith("//", pos):
            end = text.find("\n", pos)
            pos = len(text) if end < 0 else end
        elif text[pos] == "'" and (match := TOKEN.match(text, pos)) and match.lastgroup == "char":
            pos = match.end()
        else:
            depth += (text[pos] == "{") - (text[pos] == "}")
            pos += 1
    return pos


# The first argument of these models is the persisted option value, not display copy.
MODEL_ARGUMENTS = {"VideoChoice": {1, 2}, "AudioChoice": {1, 3}, "EmuChoice": {1}}


def literals(source):
    calls = []
    previous = ""
    field = ""
    position = 0
    line = 1
    pairs = {")": "(", "]": "[", "}": "{"}
    while (token := TOKEN.search(source, position)):
        start, end = token.span()
        line += source.count("\n", position, start)
        if token.lastgroup == "block":
            end = end_block(source, start)
        elif token.lastgroup in {"quote", "triple"}:
            raw = token.lastgroup == "triple"
            end = end_string(source, start, raw)
            marker = 3 if raw else 1
            value = source[start + marker:end - marker]
            known = next((frame for frame in reversed(calls)
                          if frame[1] in UI or frame[1] in INTERNAL or frame[1] in MODEL_ARGUMENTS), None)
            callee, index = known[1:] if known else ("", -1)
            scope = field if field in UI_FIELDS else callee
            if callee in MODEL_ARGUMENTS:
                scope = "model:" + callee if index in MODEL_ARGUMENTS[callee] or field in {"label", "detail"} else ""
            # The first Hint argument is the controller key, even when it is "Start" or "Select".
            is_button = callee == "Hint" and (field == "key" or (index == 0 and field != "action"))
            if callee not in INTERNAL and not is_button and re.search(r"[A-Za-z]{2}", value):
                yield line, scope, value
            previous = ""
        elif token.lastgroup not in {"line", "char"}:
            word = token[0]
            if word in {"(", "[", "{"}:
                name = previous if word == "(" and previous.isidentifier() else ""
                calls.append([word, name, 0])
            elif word in pairs and calls and calls[-1][0] == pairs[word]:
                calls.pop()
            elif word == "," and calls and calls[-1][0] == "(":
                calls[-1][2] += 1
            if word == "=" and source[end:end + 1] != "=":
                field = previous
            elif word in {",", ")", ";", "}"}:
                field = ""
            previous = word
        line += source.count("\n", start, end)
        position = end


def android_xml(path):
    return path == MAIN + "AndroidManifest.xml" or (
        path.startswith(MAIN + "res/") and path.endswith(".xml")
    )


def xml_text(source):
    parser = expat.ParserCreate(namespace_separator="}")
    result = []

    def read_attributes(_element, attributes):
        for name, value in attributes.items():
            if name.startswith(ANDROID_NS) and name.removeprefix(ANDROID_NS) in XML_FIELDS:
                field = name.removeprefix(ANDROID_NS)
                result.append((parser.CurrentLineNumber, f"android:{field}", value))

    parser.StartElementHandler = read_attributes
    parser.Parse(source, True)
    return result


def asset_scope(path):
    relative = path.removeprefix(MAIN + "assets/")
    if relative.startswith("licenses/"):
        return "license_text"
    if relative.startswith("previews/"):
        return "preview_image"
    if relative.startswith("boxart/") or relative.endswith(".tsv"):
        return "game_metadata_or_lookup_table"
    if relative.startswith(("blocklists/", "drivers/")):
        return "runtime_data"
    return "review_asset"


def tracked_paths(ref):
    args = ["git", "ls-tree", "-r", "--name-only", ref, "--"] if ref else ["git", "ls-files", "--"]
    return subprocess.check_output(args + [MAIN], cwd=ROOT, encoding="utf8").splitlines()


def sources(ref):
    names = [
        name for name in tracked_paths(ref)
        if "/third_party/" not in name and (
            name.endswith((".kt", ".cpp", ".c", ".h", ".hpp")) or android_xml(name)
        )
    ]
    if not ref:
        for name in names:
            yield name, (ROOT / name).read_text(encoding="utf8", errors="replace")
        return
    with subprocess.Popen(["git", "cat-file", "--batch"], cwd=ROOT, stdin=subprocess.PIPE, stdout=subprocess.PIPE) as git:
        for name in names:
            git.stdin.write(f"{ref}:{name}\n".encode())
            git.stdin.flush()
            header = git.stdout.readline().split()
            if len(header) != 3 or header[1] != b"blob":
                raise ValueError(f"Cannot read {ref}:{name}")
            count = int(header[2])
            raw = git.stdout.read(count)
            if len(raw) != count or git.stdout.read(1) != b"\n":
                raise ValueError(f"Incomplete Git object {ref}:{name}")
            yield name, raw.decode("utf8", errors="replace")
        git.stdin.close()


def scan(ref):
    rules_file = "devtools/cn-catalog-rules.json"
    if ref:
        exists = subprocess.run(["git", "cat-file", "-e", f"{ref}:{rules_file}"], cwd=ROOT, capture_output=True)
        rules_bytes = subprocess.check_output(["git", "show", f"{ref}:{rules_file}"], cwd=ROOT) if exists.returncode == 0 else b"{}"
    else:
        rules_bytes = (ROOT / rules_file).read_bytes()
    rules = json.loads(rules_bytes)
    excluded = {(row["file"], row["english"]) for row in rules.get("ignore", [])}
    found = defaultdict(list)
    xml_references = []
    for path, source in sources(ref):
        group = Path(path).stem
        if android_xml(path):
            for line, field, value in xml_text(source):
                origin = {"file": path, "line": line, "sink": field}
                if value.startswith(("@", "?")):
                    xml_references.append({**origin, "reference": value})
                elif value and (path, value) not in excluded:
                    found[("direct", group, value)].append(origin)
            continue
        for line, sink, value in literals(source):
            if (path, value) in excluded:
                continue
            status = "direct" if sink in UI or sink in UI_FIELDS else "model" if sink.startswith("model:") else "review"
            found[(status, group, value)].append({"file": path, "line": line, "sink": sink})
    for row in rules.get("include", []):
        key = ("review", row["module"], row["english"])
        found[key].append({"file": row["file"], "line": row["line"], "sink": "manual"})
    return found, xml_references


def resource_catalog(ref):
    paths = tracked_paths(ref) if ref else None
    for locale in ("values", "values-zh-rCN"):
        directory = f"{MAIN}res/{locale}/"
        selection = (sorted(name for name in paths if name.startswith(directory + "strings") and name.endswith(".xml"))
                     if paths is not None else sorted(
                         path.relative_to(ROOT).as_posix() for path in (ROOT / directory).glob("strings*.xml")
                     ))
        entries = {}
        for path in selection:
            raw = subprocess.check_output(["git", "show", f"{ref}:{path}"], cwd=ROOT) if ref else (ROOT / path).read_bytes()
            for node in ET.fromstring(raw):
                if node.tag not in {"string", "plurals"}:
                    continue
                key = f"{node.tag}/{node.attrib['name']}"
                if key in entries:
                    raise ValueError(f"{locale}: duplicate resource {key}")
                entries[key] = ("".join(node.itertext()) if node.tag == "string" else
                                {item.attrib["quantity"]: "".join(item.itertext()) for item in node.findall("item")})
        yield locale, entries


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", type=Path)
    parser.add_argument("--against", help="Flag newly introduced direct UI literals compared with a Git ref.")
    parser.add_argument("--module", action="append", help="Restrict the output to one or more source file stems.")
    parser.add_argument("--ref", help="Scan a Git revision instead of the working tree.")
    args = parser.parse_args()
    found, xml_references = scan(args.ref)
    before = scan(args.against)[0] if args.against else {}
    resources = dict(resource_catalog(args.ref))
    entries = [
        {"status": status, "module": group, "english": text, "sources": found[status, group, text]}
        for status, group, text in sorted(found) if not args.module or group in args.module
    ]
    counts = Counter(item["status"] for item in entries)
    regression = [
        x for x in entries if args.against and x["status"] in {"direct", "model"}
        and len(x["sources"]) > len(before.get((x["status"], x["module"], x["english"]), ()))
    ]
    catalog = {
        "scope": "Grouped source candidates; direct is sink evidence, not proof of runtime visibility.",
        "revision": args.ref or "working tree",
        "counts": dict(counts),
        "android_resources": resources,
        "android_xml_references": xml_references,
        "assets": [
            {"file": path, "category": asset_scope(path)}
            for path in tracked_paths(args.ref) if path.startswith(MAIN + "assets/")
        ],
        "entries": entries,
        "new_direct_literals": regression,
    }
    if args.out:
        args.out.parent.mkdir(parents=True, exist_ok=True)
        args.out.write_text(json.dumps(catalog, ensure_ascii=False, indent=2) + "\n", encoding="utf8")
    print(f"{len(resources['values'])} default resources; {counts['direct']} direct groups; {counts['model']} model groups; {counts['review']} review groups.")
    for item in regression[:20]:
        print(f"{item['module']}: {item['english']!r}")
    if regression:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
