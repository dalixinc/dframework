from pathlib import Path
import json, zipfile
import cairosvg
from PIL import Image,ImageDraw,ImageFont
ROOT=Path(__file__).resolve().parent
# Original vector symbols, built on a 100-unit grid. No external art or fonts in icons.
P={
 'ruby':('#F04450','#FF9A9C','#F04450','#BA122B','#680E28','#3C1428'),
 'amber':('#F5C542','#FFF1A3','#F5C542','#C78A09','#79500B','#432C13'),
 'emerald':('#48C774','#B7F4A6','#48C774','#128E4C','#075B38','#123E31'),
 'cyan':('#22C9E8','#A9F4FF','#22C9E8','#008BAE','#075578','#15374C')}
W='url(#ivory)'; S='url(#side)'; K='ink'
def path(d,f=W,s=K,w=3.4):return f'<path d="{d}" fill="{f}" stroke="{s}" stroke-width="{w}"/>'
def rect(x,y,w,h,r=3,f=W,s=K,sw=3.4):return f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{r}" fill="{f}" stroke="{s}" stroke-width="{sw}"/>'
def circ(x,y,r,f=W,s=K,sw=3.4):return f'<circle cx="{x}" cy="{y}" r="{r}" fill="{f}" stroke="{s}" stroke-width="{sw}"/>'
def ell(x,y,rx,ry,f=W,s=K,sw=3.4):return f'<ellipse cx="{x}" cy="{y}" rx="{rx}" ry="{ry}" fill="{f}" stroke="{s}" stroke-width="{sw}"/>'
def line(d,w=3.8,s=K):return path(d,'none',s,w)
def dot(x,y,r=2.5):return circ(x,y,r,K,'none',0)
I={}
def add(n,l,c,b):I[n]=(l,c,b)
add('controls','Controls','cyan',rect(17,22,66,56,7)+line('M27 35H73M27 50H73M27 65H73',3.6)+rect(34,29,11,12,3,S)+rect(59,44,11,12,3,S)+rect(43,59,11,12,3,S))
add('fields','Fields','emerald',rect(16,24,68,53,6)+rect(24,32,52,15,3,S)+line('M30 39H47',3)+rect(24,55,15,15,3,S)+line('M27 62L31 66L37 57',3.3)+line('M46 59H75M46 66H65',3))
add('toasts','Toasts','amber',path('M22 23H78Q84 23 84 29V61Q84 67 78 67H48L30 80V67H22Q16 67 16 61V29Q16 23 22 23Z')+circ(32,43,9,S)+line('M49 36H72M49 46H72M49 56H65',3.6)+line('M32 39V44',3)+dot(32,48,1.6))
add('table','Table','cyan',rect(16,23,68,55,5)+path('M16 38V28Q16 23 21 23H79Q84 23 84 28V38Z',S)+line('M16 38H84M16 58H84M39 38V78M62 38V78',3.2)+path('M40.7 59.7H60.3V76.3H40.7Z',S,'none',0))
add('notes','Notes','amber',path('M23 16H58L73 31V80H23Z')+path('M58 16V31H73',S)+line('M32 39H63M32 49H63M32 59H51M32 69H44',3.3)+path('M50 70L75 44L84 53L59 79L46 82Z',S)+line('M70 49L79 58M50 70L59 79',3))
add('users','Users','emerald',circ(63,32,12,S)+path('M50 50Q64 44 76 53Q84 60 84 72H61Z',S)+circ(36,35,15)+path('M12 76V70Q12 51 36 51Q60 51 60 70V76Z'))
add('theme','Theme','ruby',path('M49 17C27 17 14 33 14 52C14 70 30 83 49 83C61 83 66 76 60 69C54 62 59 57 68 58C82 60 87 51 84 39C80 24 66 17 49 17Z')+circ(34,36,6,'#F04450')+circ(51,28,6,'#F5C542')+circ(68,39,6,'#48C774')+circ(28,55,6,'#22C9E8'))
add('app-manager','App Manager','cyan',''.join(rect(19+33*(i%2),19+33*(i//2),29,29,6,f) for i,f in enumerate(['#22C9E8','#48C774','#F5C542','#F04450'])))
add('dns-dig','DNS Dig','cyan',circ(43,43,25)+line('M18 43H68M43 18C28 28 28 58 43 68M43 18C58 28 58 58 43 68M23 31H63M23 55H63',2.8)+circ(60,59,16,S)+circ(60,59,10)+line('M71 71L84 84',8))
add('git-browser','Git Browser','ruby',line('M31 26V75M31 52C31 39 69 55 69 26',7)+circ(31,25,10)+circ(31,75,10)+circ(69,25,10)+circ(57,46,7,S))
add('time-in-java','Time in Java','amber',circ(50,50,33)+circ(50,50,28,W,K,2)+line('M50 26V31M74 50H69M50 74V69M26 50H31',3)+line('M50 35V50L65 60',5)+circ(50,50,3,S,K,2))
add('about','About DFramework','cyan',circ(50,30,6)+path('M44 43H55V68H62V75H38V68H44V50H38V43Z'))
add('showcase','Showcase','cyan',rect(16,22,68,56,6)+path('M16 35V28Q16 22 22 22H78Q84 22 84 28V35Z',S)+dot(25,28,2)+dot(33,28,2)+dot(41,28,2)+rect(24,43,23,26,3,S)+rect(54,43,22,10,2)+rect(54,59,22,10,2))
add('tracker','Tracker 2','emerald',rect(24,23,52,58,5)+rect(36,17,28,13,4,S)+line('M32 43L37 48L46 37M32 62L37 67L46 56',4.5)+line('M53 43H68M53 62H68',3.8))
add('admin','Admin','ruby',path('M50 16L79 28V48Q79 69 50 84Q21 69 21 48V28Z')+path('M50 22L73 32V48Q73 65 50 77Q27 65 27 48V32Z',S,K,2)+circ(50,40,9)+path('M35 62V59Q35 49 50 49Q65 49 65 59V62Z'))
add('plugins','Plugins','emerald',path('M24 21H45V30C45 38 57 38 57 30V21H77V42H68C60 42 60 54 68 54H77V77H56V68C56 60 44 60 44 68V77H23V55H32C40 55 40 43 32 43H23V24Q23 21 24 21Z'))
add('dframework','DFramework','cyan',path('M24 19H47C70 19 81 31 81 50S70 81 47 81H24Z')+path('M39 33H47C60 33 66 40 66 50S60 67 47 67H39Z',S)+''.join(rect(24,21+15*i,9,14,0,f,'none',0) for i,f in enumerate(['#F04450','#F5C542','#48C774','#22C9E8'])))
# Optional business modules inspired by the subject matter of the reference, not traced.
add('stock-control','Stock Control','amber',path('M23 36L50 25L78 36V67L50 80L23 67Z',S)+path('M23 36L50 49V80L23 67Z')+path('M50 49L78 36V67L50 80Z',S)+path('M23 36L15 25L43 16L50 25L78 36L85 25L59 16L50 25L50 49L40 59L15 46Z')+path('M50 49L60 59L85 46L78 36Z'))
add('point-of-sale','Point of Sale','cyan',path('M23 44L31 24H72V44L82 66V78H18V65Z',S)+rect(35,19,34,18,3)+path('M23 44H72L82 66H18Z')+rect(24,68,52,10,2)+''.join(dot(34+11*(i%3),49+7*(i//3),2.5) for i in range(6))+line('M32 73H68',2.5))
add('cash-book','Cash Book','cyan',path('M20 24H65V75H20Q15 75 15 70V29Q15 24 20 24Z')+line('M25 25V75M34 35H56M34 43H54M34 51H49',3)+path('M55 57V75C55 82 84 82 84 75V57Z',S)+ell(69.5,57,14.5,6)+line('M55 65C55 72 84 72 84 65M55 72C55 79 84 79 84 72',2.7))
add('creditors','Creditors','ruby',rect(16,28,68,47,4)+path('M17 30L50 54L83 30',S)+line('M17 73L38 53M83 73L62 53',3)+rect(64,36,10,8,1,W,K,2))
add('debtors','Debtors','emerald',path('M17 24H64V54H17Z',S)+path('M22 19H69V49H22Z')+circ(45,34,8,S,K,2.5)+line('M27 27H32M58 41H64',2.5)+circ(68,53,12)+path('M46 81V76Q46 64 68 64Q90 64 90 76V81Z'))

def svg(n):
 label,c,body=I[n]; base,hi,mid,low,rim,ink=P[c]
 body=body.replace('"ink"',f'"{ink}"')
 return f'''<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="0 0 100 100">
 <defs>
 <linearGradient id="rim" x1="0" y1="0" x2="0.8" y2="1"><stop stop-color="{ink}"/><stop offset=".35" stop-color="{rim}"/><stop offset=".75" stop-color="{ink}"/><stop offset="1" stop-color="{rim}"/></linearGradient>
 <linearGradient id="bezel" x1="0" y1="0" x2="0.8" y2="1"><stop stop-color="{hi}"/><stop offset=".35" stop-color="{mid}"/><stop offset=".7" stop-color="{low}"/><stop offset="1" stop-color="{hi}"/></linearGradient>
 <radialGradient id="glass" cx=".35" cy=".23" r=".84"><stop stop-color="{hi}"/><stop offset=".42" stop-color="{mid}"/><stop offset=".78" stop-color="{low}"/><stop offset="1" stop-color="{rim}"/></radialGradient>
 <linearGradient id="sheen" x1="0" y1="0" x2=".25" y2="1"><stop stop-color="white" stop-opacity=".58"/><stop offset="1" stop-color="white" stop-opacity=".05"/></linearGradient>
 <linearGradient id="ivory" x1="0" y1="0" x2=".7" y2="1"><stop stop-color="#FFFFFF"/><stop offset=".7" stop-color="#F8FCFF"/><stop offset="1" stop-color="#DDEAF1"/></linearGradient>
 <linearGradient id="side" x1="0" y1="0" x2=".8" y2="1"><stop stop-color="#F4FAFC"/><stop offset="1" stop-color="{hi}"/></linearGradient>
 <clipPath id="face"><circle cx="50" cy="50" r="40.8"/></clipPath>
 </defs>
 <circle cx="50" cy="50" r="47.5" fill="url(#rim)" stroke="{ink}" stroke-width="1.4"/>
 <circle cx="50" cy="50" r="43.8" fill="url(#bezel)"/>
 <circle cx="50" cy="50" r="41.2" fill="url(#glass)" stroke="{rim}" stroke-width=".9"/>
 <g clip-path="url(#face)"><path d="M8 51C8 22 30 6 50 8C73 8 88 23 92 41C68 42 39 50 16 72C11 65 8 58 8 51Z" fill="url(#sheen)"/>
 <path d="M17 71C37 87 63 91 84 67C76 86 62 92 50 92C34 92 22 83 17 71Z" fill="{hi}" opacity=".23"/>
 <path d="M18 34A36 36 0 0 1 56 14" fill="none" stroke="white" stroke-opacity=".34" stroke-width="1.5" stroke-linecap="round"/></g>
 <g transform="translate(50 50) scale(.81) translate(-50 -50)" stroke-linecap="round" stroke-linejoin="round">{body}</g>
 </svg>'''

# V2: new original glyphs, on the same 100-unit grid.
add('port-watch','Port Watch','cyan',rect(20,19,60,61,7)+rect(30,31,40,34,3,S)+path('M36 36H64V49H58V58H42V49H36Z',W)+line('M44 36V44M50 36V44M56 36V44',2.6)+dot(33,72,2.8)+dot(43,72,2.8)+path('M60 72H72', 'none',K,4))
add('certificate-inspector','Certificate Inspector','emerald',path('M22 17H70V69H22Z')+line('M32 28H60M32 38H60M32 48H47',3.5)+path('M39 59L32 81L43 76L50 82L56 59Z',S)+circ(47,59,11,S)+circ(68,62,13)+circ(68,62,8,S,K,2.5)+line('M77 72L87 83',7))
add('d-server','D Server','cyan',path('M15 31V23H40L49 31H82V75H15Z',S)+path('M15 75L23 41H88L80 75Z')+circ(61,56,15,S)+line('M46 56H76M61 41C52 48 52 64 61 71M61 41C70 48 70 64 61 71',2.6))
add('os-commander','OS Commander','cyan',rect(14,23,72,54,6)+path('M14 35H86', 'none',K,3.4)+dot(23,29,2)+dot(31,29,2)+line('M24 44L35 54L24 64M43 65H55',5)+circ(69,55,11,S)+line('M69 55L75 49',3.8))
add('hacking-tools','Hacking Tools','ruby',path('M50 15L81 28V49Q81 69 50 85Q19 69 19 49V28Z',S)+path('M61 31L54 38L61 45L68 38Q72 50 61 54L45 71Q40 76 35 71Q30 66 35 61L51 44Q48 34 61 31Z'))
add('applet-builder','Applet Builder','emerald',rect(15,18,70,64,5)+line('M15 30H85',3.5)+rect(25,37,21,17,2,S)+rect(25,58,21,17,2)+rect(50,58,21,17,2,S)+line('M60 39V52M53.5 45.5H66.5',4.5))
# Gear with the same distinctive outline as the existing flat Settings icon.
add('settings','Settings','ruby','<g transform="scale(3.125)">'+path('M13 3H19L20 7L23 9L27 8L30 13L27 16L27 19L30 22L27 27L23 26L20 28L19 30H13L12 26L9 24L5 25L2 20L5 17V14L2 11L5 6L9 7L12 5Z',W,K,1.15)+circ(16,16,6,S,K,1.15)+circ(16,16,2,W,K,.8)+'</g>')
add('backup','Backup','ruby',path('M19 29V66C19 78 65 78 65 66V29Z',S)+ell(42,29,23,9)+line('M19 43C19 55 65 55 65 43M19 56C19 68 65 68 65 56',3)+circ(67,61,20)+line('M78 57A12 12 0 1 0 77 69',4.4)+path('M72 49L81 49L81 59Z',S,K,2.5))
phone=path('M25 18L39 30L32 43Q39 57 53 64L66 57L80 72L71 82Q62 90 45 80Q23 67 15 45Q10 30 17 22Z')+line('M20 27L32 38M61 65L73 77',3)
add('log-call','Log Call','emerald',phone+circ(68,31,15,S)+line('M60 31H76M68 23V39',4.8))
add('open-call','Open Call','emerald',phone+path('M50 19H64L70 25H86V47H50Z',S)+path('M50 47L55 31H90L85 47Z',W))
add('my-calls','My Calls','emerald',phone+circ(68,27,10,S)+path('M52 49V46Q52 36 68 36Q84 36 84 46V49Z',S))
add('time-sheet','Time Sheet','emerald',rect(19,23,53,60,5)+rect(31,17,29,13,4,S)+line('M29 42H60M29 53H49M29 64H45',3.5)+circ(68,64,19,S)+circ(68,64,15,W,K,2.4)+line('M68 54V64L76 69',3.7))

SIZES=(48,64,96,128,256,512)
COLOURS=('cyan','amber','emerald','ruby')
OLD_IDS=tuple(I)[:22]
# Keep the original symbol (including its outline and side gradient) identical.
# Only the glass/rim/bezel and reflections change between colour variants.
def variant(n,c):
    home=I[n][1]; original=svg(n)
    if c==home: return original
    label,_,body=I[n]
    I[n]=(label,c,body)
    try: target=svg(n)
    finally: I[n]=(label,home,body)
    import re
    side=r'<linearGradient id="side".*?</linearGradient>'
    target=re.sub(side,lambda m:re.search(side,original).group(),target)
    marker='<g transform="translate(50 50) scale(.81) translate(-50 -50)"'
    return target.split(marker)[0]+marker+original.split(marker)[1]

def render(n,c,sizes=SIZES):
    data=variant(n,c); name=f'{n}-{c}'
    p=ROOT/'svg'/f'{name}.svg';p.parent.mkdir(exist_ok=True);p.write_text(data)
    for size in sizes:
        p=ROOT/'png'/str(size)/f'{name}.png';p.parent.mkdir(parents=True,exist_ok=True)
        cairosvg.svg2png(bytestring=data.encode(),write_to=str(p),output_width=size,output_height=size)

def alias(n):
    import shutil
    c=I[n][1]
    shutil.copyfile(ROOT/'svg'/f'{n}-{c}.svg',ROOT/'svg'/f'{n}.svg')
    for size in SIZES:
        p=ROOT/'png'/str(size);shutil.copyfile(p/f'{n}-{c}.png',p/f'{n}.png')

def main(priority=False):
    names=list(I)[22:] if priority else list(I)
    for n in names:
        for c in ([I[n][1]] if priority else COLOURS): render(n,c)
        alias(n)
    manifest={'name':'DFramework Spectrum Jewels v2','sizes':SIZES,'palette':{k:P[k][0] for k in COLOURS},'icons':[{'id':n,'label':I[n][0],'colour':I[n][1],'colours':[I[n][1]] if priority else list(COLOURS),'state':'existing' if n in OLD_IDS else 'new','category':'Business examples' if n in OLD_IDS[17:] else 'DFramework','plain_alias':True} for n in names]}
    (ROOT/'manifest.json').write_text(json.dumps(manifest,indent=2))
if __name__=='__main__':
    import sys
    main('--priority' in sys.argv)
