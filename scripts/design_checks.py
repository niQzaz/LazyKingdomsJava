"""Project arithmetic fixtures only; not game implementation or combat simulation."""
from math import floor,ceil
def lum(h):
    s=[int(h[i:i+2],16)/255 for i in (1,3,5)]
    a=[v/12.92 if v<=0.04045 else ((v+.055)/1.055)**2.4 for v in s]
    return sum(x*y for x,y in zip(a,[.2126,.7152,.0722]))
def contrast(a,b):
    x,y=sorted([lum(a),lum(b)])
    return (y+.05)/(x+.05)
assert (140-40*2-25+35-40-25+35-40)==0
assert 150+80-ceil(60)-ceil(60*1.25)==95
assert floor(40*0.5)==20
assert floor(9*min(24,8))==72
assert 140+15+15+20==190
assert 1+.08*9==1.72
assert sum([3,5,6,10,12,10,12,8,10,10,10,6,6,12])==120
for safe_w,safe_h in [(640,360),(800,360),(960,540),(480,360),(624,344)]:
    cell=min((safe_w-16)/8,(safe_h-48-64-16)/4)
    print(f"geometry {safe_w}x{safe_h}dp cell {cell:.1f}dp >=48: {cell>=48}")
for fg,bg in [("#F5E8CA","#263B2D"),("#263B2D","#D5A64D"),("#FFFFFF","#B34F46"),("#FFFFFF","#87352F")]:
    c=contrast(fg,bg)
    print(f"contrast {fg} on {bg}: {c:.2f}:1 {'PASS' if c>=4.5 else 'FAIL'} (ordinary text criterion)")
print("7 arithmetic assertions PASS; no gameplay/build/device tests")
