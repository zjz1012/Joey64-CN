from pathlib import Path
import re
import xml.etree.ElementTree as ET

res = Path(__file__).resolve().parents[1] / "app/src/main/res"

def read(locale):
    strings = {}
    for node in ET.parse(res / locale / "strings.xml").getroot().findall("string"):
        key = node.attrib["name"]
        if key in strings:
            raise SystemExit(f"{locale}: duplicate {key}")
        strings[key] = sorted(re.findall(r"%\d+\$[a-zA-Z]", "".join(node.itertext())))
    return strings

english = read("values")
chinese = read("values-zh-rCN")
if english != chinese:
    for key in sorted(english.keys() | chinese.keys()):
        if english.get(key) != chinese.get(key):
            print(f"{key}: missing translation or different format arguments")
    raise SystemExit(1)
print(f"{len(english)} English and Simplified Chinese string resources match")
