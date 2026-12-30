"""Rebuild the demo classifier, or verify the checked-in ONNX without rewriting it."""
import argparse
import base64
import csv
import itertools
import re
import unicodedata
from pathlib import Path

import numpy as np
import onnx
import onnxruntime as ort
from onnx import helper as h, numpy_helper as nh
from sklearn.linear_model import LogisticRegression

ROOT = Path(__file__).resolve().parent
ASSETS = ROOT / "app/src/main/assets"
BUNDLE = ASSETS / "guard.onnx.b64"
RULES = [re.compile(row.split("\t")[1]) for row in
         (ASSETS / "features.tsv").read_text(encoding="utf-8").splitlines()]


def features(message):
    message = unicodedata.normalize("NFKC", message).lower().replace("’", "'")
    message = re.sub(r"[\u200b-\u200f\u202a-\u202e\u2060\ufeff]", "", message)
    message = re.sub(r"\s+", " ", message)
    return [int(bool(rule.search(message))) for rule in RULES]


def fit():
    with (ROOT / "ml/examples.tsv").open(encoding="utf-8") as source:
        samples = list(csv.DictReader(source, delimiter="\t"))
    return LogisticRegression(C=4, tol=1e-10, max_iter=1000).fit(
        [features(s["message"]) for s in samples], [int(s["label"]) for s in samples])


def export(clf):
    weights = clf.coef_.T
    scale = np.float32(np.abs(weights).max() / 127)
    params = dict(q=np.rint(weights / scale).astype(np.int8), scale=scale,
                  zero=np.int8(0), bias=clf.intercept_.astype(np.float32))
    nodes = [h.make_node(op, inputs.split(), [output]) for op, inputs, output in [
        ("DequantizeLinear", "q scale zero", "w"), ("MatMul", "x w", "z"),
        ("Add", "z bias", "logit"), ("Sigmoid", "logit", "risk")]]
    def tensor(name, width):
        return h.make_tensor_value_info(name, onnx.TensorProto.FLOAT, [1, width])
    graph = h.make_graph(nodes, "Shield", [tensor("x", len(RULES))], [tensor("risk", 1)],
                         [nh.from_array(np.asarray(v), k) for k, v in params.items()])
    return h.make_model(graph, ir_version=9, opset_imports=[h.make_opsetid("", 17)])


def verify(model, clf):
    onnx.checker.check_model(model)
    session = ort.InferenceSession(model.SerializeToString(), providers=["CPUExecutionProvider"])
    cases = np.asarray(list(itertools.product((0, 1), repeat=len(RULES))), dtype=np.float32)
    actual = np.array([session.run(["risk"], {"x": x[None, :]})[0].item() for x in cases])
    err = float(np.max(np.abs(actual - clf.predict_proba(cases)[:, 1])))
    print(f"ONNX conversion check, {len(cases)} inputs, maximum score drift {err:.6f}")
    if not err < 0.025:
        raise ValueError("Model drift, check weights or retrain")
    with (ROOT / "ml/parity.tsv").open(encoding="utf-8") as source:
        for bits, message in csv.reader(source, delimiter="\t"):
            if "".join(map(str, features(message))) != bits:
                raise ValueError("Feature parity failure on fixture " + message)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true", help="also verify bundled model, no output files")
    args = parser.parse_args()
    clf = fit()
    model = export(clf)
    verify(model, clf)
    if args.check:
        verify(onnx.load_model_from_string(base64.b64decode(BUNDLE.read_bytes())), clf)
    else:
        BUNDLE.write_text(base64.b64encode(model.SerializeToString()).decode() + "\n", encoding="ascii")
