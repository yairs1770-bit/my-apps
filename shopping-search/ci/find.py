import re,sys
hits=[n for n in re.findall("<node[^>]*>",open("u.xml").read()) if any('%s="%s"'%(k,sys.argv[1]) in n for k in("text","content-desc"))]
if not hits: sys.exit("not found: "+sys.argv[1])
a=list(map(int,re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]',hits[-1 if len(sys.argv)>2 else 0]).groups())); print((a[0]+a[2])//2,(a[1]+a[3])//2)
