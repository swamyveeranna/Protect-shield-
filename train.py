import numpy as np, onnx, onnxruntime as ort, re
from onnx import helper as h, numpy_helper as nh
from sklearn.linear_model import LogisticRegression
from pathlib import Path
from itertools import product
assets=Path("app/src/main/assets")
assets.mkdir(exist_ok=True)
patterns=[r"https?://\S+|www\.\S+","urgent|immediately|act now","verify|confirm|unlock","password|bank|account|otp","prize|winner|claim","suspended|expired|blocked"]
good=["dinner at eight","see you soon","meeting https://example.org","account statement ready","confirm dinner","urgent meeting","read https://news.example","never share your otp","delivery arrived"]
bad=["urgent verify account https://a.invalid","claim prize www.b.invalid","bank suspended unlock immediately","verify password https://c.invalid","winner claim now","account blocked verify","urgent confirm bank","password expired https://d.invalid","act now claim prize"]
def features(s):
    return [int(bool(re.search(p,s.lower()))) for p in patterns]
clf=LogisticRegression(C=4).fit(list(map(features,good+bad)),[0]*len(good)+[1]*len(bad))
w=clf.coef_.T
scale=np.float32(abs(w).max()/127)
params=dict(q=np.rint(w/scale).astype(np.int8),scale=scale,zero=np.int8(0),bias=clf.intercept_.astype(np.float32))
nodes=[h.make_node(op,args.split(),[out]) for op,args,out in [
 ("DequantizeLinear","q scale zero","w"),("MatMul","x w","z"),("Add","z bias","logit"),("Sigmoid","logit","risk")]]
def tensor(name,n):
    return h.make_tensor_value_info(name,onnx.TensorProto.FLOAT,[1,n])
graph=h.make_graph(nodes,"Shield",[tensor("x",6)],[tensor("risk",1)],[nh.from_array(np.asarray(v),k) for k,v in params.items()])
model=h.make_model(graph,ir_version=9,opset_imports=[h.make_opsetid("",17)])
onnx.checker.check_model(model)
session=ort.InferenceSession(model.SerializeToString(),providers=["CPUExecutionProvider"])
def score(row):
    return session.run(None,{"x":np.array([row],dtype=np.float32)})[0].item()
cases=list(product([0,1],repeat=6))
assert max(abs(np.array(list(map(score,cases)))-clf.predict_proba(cases)[:,1]))<.01
assert score(features("Lunch tomorrow"))<.8<=score(features("Urgent verify bank account https://test.invalid"))
onnx.save(model,assets/"guard.onnx")
(assets/"patterns.txt").write_text("\n".join(patterns)+"\n",encoding="utf-8")
