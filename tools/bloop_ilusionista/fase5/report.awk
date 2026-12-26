BEGIN {
    FS = OFS = ","
    print "stage","scenario","oldBitmapBytes","newBitmapBytes","savedPercent"
}
NR > 1 {
    key = $2
    if (key ~ /^oldHome/) key = "oldHome"
    if (key ~ /^oldDesktop/) key = "oldDesktop"
    if (key ~ /^legacySmall/) key = "legacySmall"
    bytes[$1,key] += $5
}
function row(name,old,current) {
    if (old <= 0 || current <= 0 || current >= old) exit 1
    print s,name,old,current,sprintf("%.2f",100*(1-current/old))
}
END {
    for (i=1; i<=2; i++) {
        s = i==1 ? "BABY" : "ADULT"
        h = bytes[s,"oldHome"]
        d = bytes[s,"oldDesktop"]
        p = bytes[s,"originalCare"]
        m = bytes[s,"motion"]
        if (h != 8*384*384*4 || d != 8*240*240*4 || p != 24*256*256*4) exit 1
        row("homeWithScheduledSleep",h+p,m)
        row("desktop160Cold",bytes[s,"legacySmall"],bytes[s,"small"])
        row("desktop240",d,m)
        row("both240",h+p+d,m)
        row("carePanel",p,bytes[s,"panel"])
        row("desktop240Feed",d+p,m+bytes[s,"FEED"])
        row("desktop240Rest",d+p,m+bytes[s,"REST"])
    }
}
