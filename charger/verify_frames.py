import gzip, numpy as np
from PIL import Image
import importlib.util, sys
spec=importlib.util.spec_from_file_location("bf","build_frames.py")
bf=importlib.util.module_from_spec(spec); spec.loader.exec_module(bf)

for rot in ("cw","ccw"):
    raw=gzip.open(f"build/frames/{rot}/096_0.raw.gz","rb").read()
    print(rot, "raw bytes", len(raw), "expected", bf.FB_W*bf.VIRT_H*4)
    arr=np.frombuffer(raw,np.uint8).reshape(bf.VIRT_H,bf.FB_W,4)
    b0=arr[:600]; b1=arr[600:1200]; b2=arr[1200:1800]
    print("  bands identical:", np.array_equal(b0,b1) and np.array_equal(b1,b2))
    rgb=b0[:,:,:3]
    print("  R==B everywhere:", bool(np.array_equal(rgb[:,:,0],rgb[:,:,2])))
    # recover portrait design
    im=Image.fromarray(rgb)
    port = im.rotate(90,expand=True) if rot=="cw" else im.rotate(-90,expand=True)
    ref = bf.render(96,0)
    a=np.asarray(port).astype(int); b=np.asarray(ref).astype(int)
    print("  recovered size", port.size, "ref", ref.size, "maxdiff", int(np.abs(a-b).max()), "meandiff", round(float(np.abs(a-b).mean()),3))
    # sample some known points
    print("  center pixel (bolt area)", rgb[300,512].tolist())
