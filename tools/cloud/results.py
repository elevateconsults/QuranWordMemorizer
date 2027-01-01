"""Prints a short summary of the last test run."""
import glob
import xml.etree.ElementTree as E

for f in sorted(glob.glob("app/build/test-results/testDebugUnitTest/*.xml")):
    r = E.parse(f).getroot()
    print(r.get("name").split(".")[-1], "tests", r.get("tests"), "fail", r.get("failures"), "err", r.get("errors"))
    for t in r.iter("testcase"):
        for x in t.findall("failure") + t.findall("error"):
            lines = x.text.split("\n")
            ours = [l for l in lines if "\tat" in l and "quranwordmemorizer." in l][:5]
            print("##", t.get("name"), *[l[:400] for l in lines[:3]], *ours, sep="\n")
