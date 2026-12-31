import json,struct,zlib,urllib.parse as u
from http.server import *
def png(c,s):
    n=240; rows=b""
    for y in range(n):
        rows+=b"\0"
        for x in range(n):
            a,b=x-120,y-120
            on=(a*a+b*b<8100) if s==0 else (abs(a)<80 and abs(b)<60) if s==1 else (abs(a)<45 and -95<b<95)
            rows+=bytes(c if on else (255,255,255))
    k=lambda t,d:struct.pack(">I",len(d))+t+d+struct.pack(">I",zlib.crc32(t+d))
    return b"\x89PNG\r\n\x1a\n"+k(b"IHDR",struct.pack(">IIBBBBB",n,n,8,2,0,0,0))+k(b"IDAT",zlib.compress(rows))+k(b"IEND",b"")
C=[(52,120,200),(230,140,40),(60,150,90),(120,120,130)]
T=["Cordless drill 20V with two batteries and charger","Compact electric drill for home use","Drill bit set, 100 pieces, for wood and metal","Hammer drill with carrying case and side handle"]
class H(BaseHTTPRequestHandler):
    def do_GET(s):
        p=u.urlparse(s.path); q=u.parse_qs(p.query); print("REQ",p.path,{k:v for k,v in q.items() if k!="api_key"},flush=True)
        code=200; t="application/json"
        if p.path=="/page": b=b"<html><meta name=viewport content='width=device-width'><body style='font:24px sans-serif;text-align:center'><h1>Video page</h1><a href='http://example.com'>other site</a></body></html>"; t="text/html"
        elif p.path.startswith("/i"): i=int(p.path[2]); b=png(C[i],i%3); t="image/png"
        elif q["api_key"][0].startswith("bad"): code=401; b=b'{"error":"Invalid API key"}'
        elif q["engine"][0]=="google_videos":
            n=int(q["start"][0]); L=["https://www.youtube.com/watch?v=aqz-KE-bpKQ","http://10.0.2.2:8099/page","https://vimeo.com/1084537"]
            b=json.dumps({"video_results":[{"title":x,"link":L[i],"thumbnail":"http://10.0.2.2:8099/i%d"%(i+1),"duration":"12:42"} for i,x in enumerate(["Big Buck Bunny short film","נוף הרי הגליל","Mountain lakes from above"])] if n<20 else []}).encode()
        elif q["engine"][0]=="ebay_product": b=json.dumps({"product_results":{"media":[{"type":"image","image":[{"link":"http://10.0.2.2:8099/i%d"%i}]} for i in range(4)]}}).encode()
        elif q["engine"][0]=="amazon_product": b=json.dumps({"product_results":{"thumbnails":["http://10.0.2.2:8099/i%d"%i for i in range(3)]}}).encode()
        else:
            e=q["engine"][0]=="ebay"; r=[]
            for i,x in enumerate(T):
                o={"title":x,"product_id":"10%d"%i,"asin":"B0%d"%i,"thumbnail":"http://10.0.2.2:8099/i%d"%i}
                if e: o.update(condition="Brand New",price={"raw":"$49.90","extracted":49.9} if i else {"from":{"raw":"$35.00"},"to":{"raw":"$60.00"}})
                else: o.update(rating=4.6,price="$64.99")
                r.append(o)
            b=json.dumps({"organic_results":r}).encode()
        s.send_response(code); s.send_header("Content-Type",t); s.end_headers(); s.wfile.write(b)
    def log_message(s,*a): pass
ThreadingHTTPServer(("0.0.0.0",8099),H).serve_forever()
