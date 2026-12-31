import re,sys
for n in re.findall("<node[^>]*>",open("u.xml").read()):
    if any('%s="%s"'%(k,sys.argv[1]) in n for k in("text","content-desc")):
        a=list(map(int,re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]',n).groups())); print((a[0]+a[2])//2,(a[1]+a[3])//2); break
else: sys.exit("not found: "+sys.argv[1])
