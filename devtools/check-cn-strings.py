from pathlib import Path
import re
import xml.etree.ElementTree as ET

res = Path(__file__).resolve().parents[1] / "app/src/main/res"

def format_args(text, locale, key):
    if re.search(r"(?<!%)%[a-zA-Z]", text):
        raise SystemExit(f"{locale}: non-positional format specifier in {key}: {text!r}")
    return sorted(re.findall(r"%\d+\$[a-zA-Z]", text))

def read(locale):
    strings = {}
    resources = [node for path in sorted((res / locale).glob("strings*.xml"))
                 for node in ET.parse(path).getroot()]
    for node in (node for node in resources if node.tag == "string"):
        key = node.attrib["name"]
        if key in strings:
            raise SystemExit(f"{locale}: duplicate {key}")
        strings[key] = format_args("".join(node.itertext()), locale, key)
    for node in (node for node in resources if node.tag == "plurals"):
        key = "plurals/" + node.attrib["name"]
        variants = {item.attrib["quantity"]: format_args("".join(item.itertext()), locale, key)
                    for item in node.findall("item")}
        if key in strings or "other" not in variants:
            raise SystemExit(f"{locale}: duplicate plural or missing other: {key}")
        if any(args != variants["other"] for args in variants.values()):
            raise SystemExit(f"{locale}: inconsistent format arguments in {key}")
        strings[key] = variants["other"]
    return strings

english = read("values")
chinese = read("values-zh-rCN")
if english != chinese:
    for key in sorted(english.keys() | chinese.keys()):
        if english.get(key) != chinese.get(key):
            print(f"{key}: missing translation or different format arguments")
    raise SystemExit(1)
# Check resource references before waiting for a full Android compilation.
source_root = res.parent / "java"
missing = set()
for source in source_root.rglob("*.kt"):
    content = source.read_text(encoding="utf8")
    for kind, name in re.findall(r"(?<!android\.)\bR\.(string|plurals)\.(\w+)", content):
        key = f"plurals/{name}" if kind == "plurals" else name
        if key not in english:
            missing.add((source.relative_to(source_root).as_posix(), key))
if missing:
    for path, key in sorted(missing):
        print(f"{path}: missing resource {key}")
    raise SystemExit(1)

print(f"{len(english)} English and Simplified Chinese string and plural resources match")
