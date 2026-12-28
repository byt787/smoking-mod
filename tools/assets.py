"""Erzeugt alle Modelle, Texturen und Sprachdateien der Mod. Braucht Pillow."""
import json,random,glob,os,math
from PIL import Image,ImageDraw
R=os.path.dirname(os.path.dirname(os.path.abspath(__file__)))+'/src/main/resources/assets/rauchen/'
for d in('models/item','items','textures/item'):
    for f in glob.glob(R+d+'/*'): os.remove(f)
for d in('textures/particle','textures/gui','textures/item'): os.makedirs(R+d,exist_ok=True)
random.seed(7)
cl=lambda v:max(0,min(255,int(v)))
# --- eine Textur mit 16 Materialien à 8x8 Pixel ---
im=Image.new('RGBA',(32,64))
REG={}
def mat(name,i,f):
    ox,oy=(i%4)*8,(i//4)*8; REG[name]=(i%4*4,i//4*2)
    for y in range(8):
        for x in range(8): im.putpixel((ox+x,oy+y),tuple(cl(v) for v in f(x,y))+(255,))
def n(a): return random.randint(-a,a)
def sh(c,k): return tuple(v*k for v in c)
def add(c,k): return tuple(v+k for v in c)
def pick(p): return lambda x,y: random.choice(p)
mat('papier',0,lambda x,y:add((242,238,228),n(3)-(7 if x%4==3 else 0)-y*.8))
mat('filter',1,lambda x,y:random.choice([(214,143,68),(222,154,80),(205,132,58),(214,143,68),(186,112,44)]) if x not in(0,) else (232,190,96))
mat('asche',2,pick([(150,148,146),(120,118,117),(96,94,95),(176,173,170),(70,68,70)]))
mat('glut',3,pick([(255,92,18),(255,138,30),(232,58,14),(255,176,56),(196,38,14)]))
mat('tabak',4,lambda x,y:add(random.choice([(104,62,36),(92,53,30),(116,72,42)]),-8 if (x+y)%4==0 else 0))
mat('gold',5,lambda x,y:(250,222,130) if y in(1,6) else ((178,32,44) if 2<=y<=5 and (x+y)%4 else (226,176,74)))
mat('holz',6,lambda x,y:add((132,66,38) if (y+(x//5))%3 else (104,48,28),n(5)+(14 if y==0 else 0)))
mat('schwarz',7,lambda x,y:add((38,38,44),n(3)+(18 if y==0 else 0)+(10 if x==0 else 0)))
mat('metall',8,lambda x,y:add([(226,230,236),(204,209,218),(186,191,202),(170,175,188),(160,165,178),(150,155,168),(138,143,156),(122,127,140)][y],n(3)))
mat('farbe',9,lambda x,y:add((226,226,226),(26 if y==0 or x==0 else 0)-(34 if y==7 or x==7 else 0)+n(3)))
mat('glas',10,lambda x,y:add((214,214,214),(41 if (x-y)%8 in(1,2) else 0)-y*7+n(3)))
mat('led_aus',11,lambda x,y:(60,70,80) if 0<x<7 and 0<y<7 else (30,32,38))
mat('led_an',12,lambda x,y:(130,255,214) if 0<x<7 and 0<y<7 else (30,32,38))
mat('schlauch',13,lambda x,y:add((236,236,236) if (x+y)%4<2 else (170,170,170),n(3)))
mat('flamme',14,lambda x,y:(255,176+y*4,50+y*6))
mat('kern',15,lambda x,y:(255,248,214))
mat('gras',16,pick([(74,122,48),(96,148,60),(58,98,40),(122,160,70),(150,110,60)]))
mat('schuppen',17,lambda x,y:add([(108,50,168),(86,36,140),(132,72,196)][(x//2+(y//2)*2)%3],(12 if y%2==0 else -8)+n(3)))
mat('seife',18,lambda x,y:[(190,236,255),(224,214,255),(255,224,244),(214,255,236)][(x//2+y//2)%4])
mat('bonbon',19,lambda x,y:add((236,236,236) if int(math.atan2(y-3.5,x-3.5)*1.3+math.hypot(x-3.5,y-3.5)*.9+9)%2 else (176,176,176),n(4)))
mat('kaffee',20,lambda x,y:add((92,56,34),n(5)+(26 if (x-3)**2+(y-4)**2 in(4,5) else 0)))
mat('dose',21,lambda x,y:(250,250,250) if (x,y) in((4,1),(3,2),(4,2),(2,3),(3,3),(4,3),(5,3),(3,4),(4,4),(3,5)) else add((176,176,176),(30 if x==1 else 0)-(30 if x==7 else 0)+n(4)))
mat('chip',22,lambda x,y:add((240,196,92),n(10)-(26 if (x*3+y*5)%11==0 else 0)))
mat('tuete',23,lambda x,y:(250,222,130) if y==4 else add((222,222,222),(24 if x in(1,2) else 0)-(26 if x==7 else 0)+n(5)))
mat('kaugummi',24,lambda x,y:(255,255,255) if (x,y) in((1,1),(2,1),(1,2)) else add((224,224,224),-y*4+n(2)))
mat('rot',27,lambda x,y:add((196,44,52),(30 if y==0 or x==0 else 0)-(34 if y==7 or x==7 else 0)+n(4)))
mat('box',25,lambda x,y:(28,30,36) if (x-3.5)**2+(y-3.5)**2>14.5 else (150,154,164) if (x-3.5)**2+(y-3.5)**2>8.5 else (92,96,106) if (x-3.5)**2+(y-3.5)**2<1.5 else (46,48,56))
mat('kassette',26,lambda x,y:(236,228,206) if y in(1,) else (30,26,30) if (x in(2,5) and y==4) else (222,120,60) if y in(2,6) else (206,196,172) if 0<x<7 and 0<y<7 else (60,64,72))
im.save(R+'textures/item/teile.png')
# --- Muster: links 8x16 für hohe Flächen, rechts 8x8 für breite ---
def heart(x,y): return ('........','.##..##.','########','########','.######.','..####..','...##...','........')[y][x]=='#'
def muster(k,x,y):
    if k=='creeper':
        face=('........','.##..##.','.##..##.','...##...','..####..','..####..','..#..#..','........')[y][x]=='#'
        return (18,30,16) if face else add((92,186,80),random.choice((-26,-12,0,10,24)))
    if k=='enderman':
        if y==3 and x!=3 and x!=4: return (250,196,255) if x in(1,6) else (204,82,242)
        return add((24,20,30),n(5))
    if k=='flammen':
        h=y-(3+[1,3,0,2,4,1,3,2][x]*.8)
        return (34,26,30) if h<0 else (222,62,28) if h<1.4 else (248,136,34) if h<3 else (255,214,84)
    if k=='herzen': return (232,56,96) if heart(x,y) else (255,226,234)
    star=(x*7+y*13)%23
    return (255,255,255) if star==0 else (190,170,255) if star==7 else add((44+x*6,24+y*2,92+y*9),n(6))
DESIGNS=('creeper','enderman','flammen','herzen','galaxie')
for k in DESIGNS:
    m=Image.new('RGBA',(16,16))
    for y in range(16):
        for x in range(16): m.putpixel((x,y),tuple(cl(v) for v in muster(k,x%8,y%8))+(255,))
    m.save(R+f'textures/item/muster_{k}.png')
# Regenbogen mit weichen Rändern
m=Image.new('RGBA',(128,64))
for y in range(64):
    for x in range(128):
        t=(62-math.hypot(x-63.5,y-63.5))/18
        if 0<=t<1:
            c=[(255,70,70),(255,150,50),(255,236,80),(90,226,100),(70,170,255),(110,90,240),(190,90,230)][int(t*7)]
            m.putpixel((x,y),c+(int(170*min(1,t*7+.3,(1-t)*7+.3)*min(1,(64-y)/14+.1)),))
m.save(R+'textures/item/regenbogen.png')
TINT={'farbe','glas','schlauch','bonbon','dose','tuete','kaugummi'}
def cube(a,b,m,light=0):
    u0,v0=REG[m]; d=[b[i]-a[i] for i in range(3)]
    sp=lambda v:max(.5,min(4,v/2))
    fs={}
    for f,(w,h) in {'north':(d[0],d[1]),'south':(d[0],d[1]),'east':(d[2],d[1]),'west':(d[2],d[1]),'up':(d[0],d[2]),'down':(d[0],d[2])}.items():
        F={'uv':[u0,v0,round(u0+sp(w),2),round(v0+sp(h)/2,2)],'texture':'#t'}
        if m in TINT:F['tintindex']=0
        fs[f]=F
    e={'from':[round(v,3) for v in a],'to':[round(v,3) for v in b],'faces':fs}
    if light:e['light_emission']=light
    return e
def deco(a,b,wide=False):
    """Muster rundherum auf den vier Seiten, ganz knapp über der Fläche."""
    e=.04; uv=[8,0,16,8] if wide else [0,0,8,16]
    return {'from':[a[0]-e,a[1],a[2]-e],'to':[b[0]+e,b[1],b[2]+e],'faces':{f:{'uv':uv,'texture':'#d'} for f in('north','south','east','west')}}
def designs(name,els,decos,gui=None):
    model(name,els,gui)
    for k in DESIGNS: model(f'{name}_{k}',els+decos,gui,k)
def rod(z0,z1,r,m,light=0,cy=8): return cube([8-r,cy-r,z0],[8+r,cy+r,z1],m,light)
def model(name,els,gui=None,design=None):
    M={'textures':{'t':'rauchen:item/teile','particle':'rauchen:item/teile'},'gui_light':'front','elements':els}
    if design: M['textures']['d']='rauchen:item/muster_'+design
    if gui: M['display']={'gui':gui}
    it={'type':'minecraft:model','model':'rauchen:item/'+name}
    if any('tintindex' in f for e in els for f in e['faces'].values()): it['tints']=[{'type':'minecraft:dye','default':-1}]
    json.dump(M,open(R+f'models/item/{name}.json','w'),indent=1); json.dump({'model':it},open(R+f'items/{name}.json','w'),indent=1)
G=lambda s,r=(25,130,0),t=(0,0,0):{'rotation':list(r),'translation':list(t),'scale':[s]*3}
CG=G(1.15,(25,120,0))
F=[rod(10,13,.78,'filter')]
model('zigarette_neu',F+[rod(1,10,.75,'papier')])
for s in range(10):
    p=2+6.4*s/9
    model(f'zigarette_{s}',F+[rod(p,10,.75,'papier'),rod(p-.5,p,.76,'glut',11),rod(p-1,p-.5,.68,'asche')],CG)
    model(f'zigarette_{s}_zug',F+[rod(p,10,.75,'papier'),rod(p-.8,p,.79,'glut',15),rod(p-1,p-.8,.68,'asche',6)])
C=[rod(12.3,13.3,.95,'tabak'),rod(9.6,11,1.28,'gold')]
model('zigarre_neu',C+[rod(-.5,12.3,1.2,'tabak'),rod(-1,-.5,.95,'tabak')])
for s in range(10):
    p=0+8*s/9
    model(f'zigarre_{s}',C+[rod(p,12.3,1.2,'tabak'),rod(p-.5,p,1.21,'glut',11),rod(p-1.3,p-.5,1.08,'asche')],G(1.0,(25,120,0)))
    model(f'zigarre_{s}_zug',C+[rod(p,12.3,1.2,'tabak'),rod(p-.9,p,1.24,'glut',15),rod(p-1.3,p-.9,1.08,'asche',6)])
model('radio',[cube([0,0,5],[16,9,11],'rot'),cube([-.2,8.6,4.8],[16.2,9.3,11.2],'metall'),cube([-.2,-.1,4.8],[16.2,.5,11.2],'schwarz'),
    cube([.7,1,4.6],[6,6.6,5],'box'),cube([10,1,4.6],[15.3,6.6,5],'box'),cube([6.4,1.4,4.7],[9.6,4.4,5],'kassette'),cube([6.4,4.9,4.6],[9.6,6.4,5],'led_an',10),
    *[cube([1.2+i*1.6,7.2,4.6],[2.2+i*1.6,8,5],'metall' if i%3 else 'gold') for i in range(9)],
    cube([1.6,9.3,7.4],[2.8,12.6,8.6],'metall'),cube([13.2,9.3,7.4],[14.4,12.6,8.6],'metall'),cube([1.6,12.4,7.2],[14.4,13.6,8.8],'schwarz'),
    cube([14.9,9.3,9.6],[15.3,18,10],'metall'),cube([14.7,18,9.4],[15.5,18.8,10.2],'glut')])
def pipe(top,l):
    b=[cube([7.2,7.5,12],[8.8,8.5,14],'schwarz'),cube([7.4,7.4,9.6],[8.6,8.6,12],'schwarz'),cube([7.1,7.1,9.1],[8.9,8.9,9.6],'metall'),cube([7.2,7,5],[8.8,8.7,9.1],'holz'),
       cube([6.2,6.4,1.7],[9.8,7.4,5.3],'holz'),cube([5.8,7.4,1.3],[10.2,11,2.1],'holz'),cube([5.8,7.4,4.9],[10.2,11,5.7],'holz'),cube([5.8,7.4,2.1],[6.6,11,4.9],'holz'),cube([9.4,7.4,2.1],[10.2,11,4.9],'holz'),
       cube([6.6,7.4,2.1],[9.4,10.5,4.9],top,l)]
    return b
PG=G(1.0,(25,120,0),(0,-1,0))
model('pfeife',pipe('tabak',0)); model('pfeife_an',pipe('asche',0)+[cube([7.2,10.5,2.7],[8.8,10.7,4.3],'glut',11)],PG); model('pfeife_an_zug',pipe('glut',15))
def vape(l,g):
    return [cube([5.9,1,6.7],[10.1,9.4,9.3],'farbe'),cube([5.7,.6,6.5],[10.3,1.2,9.5],'schwarz'),cube([5.7,9.2,6.5],[10.3,9.8,9.5],'schwarz'),
        cube([6.7,5.6,9.25],[9.3,8.4,9.5],l,g),cube([7.3,3.4,9.25],[8.7,4.6,9.6],'metall'),cube([7,9.8,7],[9,11.4,9],'glas'),cube([7.2,11.4,7.2],[8.8,12,8.8],'metall'),cube([7.35,12,7.35],[8.65,13.6,8.65],'schwarz')]
VD=[deco([5.9,1.2,6.7],[10.1,9.2,9.3])]
designs('vape',vape('led_aus',0),VD,G(1.15,(10,25,-10),(0,1,0))); designs('vape_zug',vape('led_an',15),VD)
model('shisha_schlauch',[rod(10.5,13.5,.6,'metall'),rod(9.8,10.5,1,'gold'),rod(4.5,9.8,.95,'holz'),rod(4,4.5,1.05,'gold'),rod(1.5,4,.85,'schlauch'),
    cube([7.15,2,0],[8.85,8.85,1.7],'schlauch'),cube([7.15,-5,.8],[8.85,2.2,2.5],'schlauch'),cube([7.15,-14,1.8],[8.85,-4.8,3.5],'schlauch')])
model('shisha',[cube([4,0,4],[12,1,12],'metall'),cube([3.4,1,3.4],[12.6,4.4,12.6],'glas'),cube([4.4,4.4,4.4],[11.6,6,11.6],'glas'),cube([6,6,6],[10,7.6,10],'glas'),cube([5.7,7.6,5.7],[10.3,8.4,10.3],'gold'),
    cube([7.1,8.4,7.1],[8.9,12,8.9],'metall'),cube([6.5,12,6.5],[9.5,13,9.5],'gold'),cube([7.1,13,7.1],[8.9,16,8.9],'metall'),cube([5,16,5],[11,16.5,11],'metall'),cube([7.2,16.5,7.2],[8.8,17.6,8.8],'metall'),
    cube([6.2,17.6,6.2],[9.8,19.6,9.8],'holz'),cube([6,19.6,6],[10,19.9,10],'metall'),cube([6.6,19.9,6.6],[7.9,20.9,7.9],'glut',14),cube([8.2,19.9,7.6],[9.4,20.8,9],'glut',12),
    cube([10,9,7.4],[12.5,10.2,8.6],'metall'),cube([12.5,2,7.3],[13.9,10.2,8.7],'schlauch'),cube([12.5,0,7.3],[13.9,2,13],'schlauch')],G(.72,(15,35,0),(0,-1.6,0)))
# Joint: vorne dicker, hinten Pappfilter
def cone(p,q):
    o=[]; z=p
    while z<q-.01:
        e=min(q,(int(z/2.5)+1)*2.5); r=1.12-.045*(z+e)/2; o.append(rod(z,e,r,'papier')); z=e
    return o
model('joint_neu',[rod(10.5,13,.62,'filter')]+cone(0,10.5)+[rod(-1.2,0,.45,'papier')])
for s in range(10):
    p=1+8*s/9
    model(f'joint_{s}',[rod(10.5,13,.62,'filter')]+cone(p,10.5)+[rod(p-.5,p,1.1-.045*p,'glut',11),rod(p-1.1,p-.5,.95-.045*p,'asche')],CG)
    model(f'joint_{s}_zug',[rod(10.5,13,.62,'filter')]+cone(p,10.5)+[rod(p-.8,p,1.14-.045*p,'glut',15),rod(p-1.1,p-.8,.95-.045*p,'asche',6)])
def bong(top,l):
    return [cube([4.6,0,4.6],[11.4,.8,11.4],'metall'),cube([4.9,.8,4.9],[11.1,4.6,11.1],'glas'),cube([5.7,4.6,5.7],[10.3,5.8,10.3],'glas'),cube([6.7,5.8,6.7],[9.3,14.4,9.3],'glas'),
      cube([6.4,8.6,6.4],[9.6,9.4,9.6],'gold'),cube([6.4,14.4,6.4],[9.6,15.4,9.6],'glas'),cube([7.5,3.4,3],[8.5,4.4,5],'metall'),cube([7.5,4.4,2.6],[8.5,6,3.6],'metall'),
      cube([6.8,6,1.9],[9.2,7.2,4.3],'glas'),cube([7,7.2,2.1],[9,7.7,4.1],top,l)]
BD=[deco([4.9,.8,4.9],[11.1,4.6,11.1],True),deco([6.7,5.8,6.7],[9.3,14.4,9.3])]
designs('bong',bong('gras',0),BD,G(.95,(15,35,0),(0,0,0))); designs('bong_zug',bong('glut',15),BD)
def dragon(l,m):
    return [cube([7.2,7.5,12],[8.8,8.5,14],'schwarz'),cube([7.3,7.3,9.4],[8.7,8.7,12],'gold'),cube([7.1,6.9,5.2],[8.9,8.7,9.4],'schuppen'),
      cube([5.8,6.4,1],[10.2,10.8,5.4],'schuppen'),cube([6.4,6.8,-1.4],[9.6,8.8,1],'schuppen'),cube([6.8,6.2,-1],[9.2,6.8,1],'schwarz'),
      cube([5.6,9,1.2],[6,9.9,2.4],'led_an',13),cube([10,9,1.2],[10.4,9.9,2.4],'led_an',13),cube([6,10.8,4],[6.9,12.8,5],'gold'),cube([9.1,10.8,4],[10,12.8,5],'gold'),
      cube([6.8,10.8,1.8],[9.2,11.2,3.8],m,l)]
DG=G(1.0,(25,120,0),(0,-1,0))
model('drachenpfeife',dragon(11,'glut'),DG); model('drachenpfeife_zug',dragon(15,'flamme'))
model('seifenblasen',[cube([7.3,7.3,9],[8.7,8.7,14],'farbe'),cube([7.1,7,4.5],[8.9,8.7,9],'farbe'),cube([6.2,6.6,1.5],[9.8,8,5.1],'farbe'),cube([5.7,8,1],[10.3,11,1.8],'farbe'),cube([5.7,8,4.8],[10.3,11,5.6],'farbe'),
      cube([5.7,8,1.8],[6.5,11,4.8],'farbe'),cube([9.5,8,1.8],[10.3,11,4.8],'farbe'),cube([6.5,8,1.8],[9.5,10.4,4.8],'seife',9)],DG)
base=[cube([6.4,3,7.1],[9.6,9,8.9],'farbe'),cube([6.6,9,7.2],[8.6,10.2,8.8],'metall'),cube([8.6,9,7.5],[9.5,9.8,8.5],'schwarz')]
FD=[deco([6.4,3,7.1],[9.6,9,8.9])]
designs('feuerzeug',base,FD); designs('feuerzeug_an',base+[cube([6.9,10.2,7.4],[8.3,12.4,8.6],'flamme',15),cube([7.2,12.4,7.6],[8,13.6,8.4],'flamme',15),cube([7.25,10.3,7.35],[7.95,11.4,8.65],'kern',15)],FD)
# --- Schachtel mit Ring für den Antrag ---
model('ringbox',[cube([4.5,4,5],[11.5,7,11],'farbe'),cube([5,7,5.5],[11,7.6,10.5],'papier'),cube([4.5,7,10.6],[11.5,13,12],'farbe'),cube([5.2,7.6,10.3],[10.8,12.4,10.6],'papier'),
 cube([6.4,7.6,7.6],[7.2,10,8.4],'gold',6),cube([8.8,7.6,7.6],[9.6,10,8.4],'gold',6),cube([6.4,9.8,7.6],[9.6,10.6,8.4],'gold',6),cube([7.3,10.6,7.3],[8.7,11.8,8.7],'metall',12)])
# --- Joint drehen: Papier, Gras, halb gerollt, fertig ---
FI=rod(10.8,13,.6,'filter')
model('drehen_0',[cube([5.2,7.5,0],[10.8,7.7,13],'papier'),cube([4.9,7.7,0],[5.2,8.2,13],'papier'),cube([10.8,7.7,0],[11.1,8.2,13],'papier')])
model('drehen_1',[cube([5.2,7.2,0],[10.8,7.4,13],'papier'),cube([4.9,7.4,0],[5.2,8.1,13],'papier'),cube([10.8,7.4,0],[11.1,8.1,13],'papier'),FI,
      cube([7,7.4,.6],[9,8.5,10.6],'gras'),cube([6.4,7.4,1.5],[9.6,7.9,9.8],'gras'),cube([7.4,8.5,2.5],[8.6,8.9,8],'gras')])
model('drehen_2',[cube([6.6,6.9,0],[9.4,7.1,13],'papier'),cube([6.4,7,0],[6.6,9.8,13],'papier'),cube([9.4,7,0],[9.6,8.9,13],'papier'),FI,cube([6.8,7.1,.4],[9.2,8.6,10.7],'gras')])
model('drehen_3',[rod(10.5,13,.62,'filter')]+cone(0,10.5)+[cube([7,9,.4],[7.2,10.4,10.4],'papier')])
# --- Für Nichtraucher ---
UG=G(1.05,(15,30,0),(0,.6,0))
def candy(z): return [cube([5.5,6.3,z],[10.5,9.7,z+2.2],'bonbon'),cube([6.3,5.5,z],[9.7,10.5,z+2.2],'bonbon'),cube([5.9,5.9,z+.2],[10.1,10.1,z+2],'bonbon')]
model('lolli',candy(1.5)+[rod(3.7,14,.38,'papier')],G(1.1,(30,60,0)))
model('lolli_mund',candy(11.2)+[rod(3,11.2,.38,'papier')])
model('kaugummi',[cube([6,3.6,6.9],[10,9.6,9.1],'farbe'),cube([5.95,5.6,6.85],[10.05,7.4,9.15],'papier'),cube([6.3,9.6,7.3],[7.4,11,8.7],'metall'),cube([7.5,9.6,7.3],[8.6,10.4,8.7],'metall'),cube([8.7,9.6,7.3],[9.8,10.2,8.7],'metall')],UG)
for k in range(8):
    q=.7+k*.62; o=[]
    for f,h in((1,.55),(.55,1),(.82,.82)):
        o.append(cube([8-q*f,8-q*h,10-q-q*.78],[8+q*f,8+q*h,10-q+q*.78],'kaugummi'))
    model(f'kaugummi_{k}',o+[cube([8-q*.6,8-q*.6,10-2*q],[8+q*.6,8+q*.6,10],'kaugummi')])
mug=[cube([5.4,3,5.4],[10.6,3.7,10.6],'farbe'),cube([5.4,3.7,5.4],[10.6,9.8,6.1],'farbe'),cube([5.4,3.7,9.9],[10.6,9.8,10.6],'farbe'),cube([5.4,3.7,6.1],[6.1,9.8,9.9],'farbe'),cube([9.9,3.7,6.1],[10.6,9.8,9.9],'farbe'),
     cube([6.1,3.7,6.1],[9.9,8.9,9.9],'kaffee'),cube([10.6,4.6,7.4],[12.5,5.4,8.6],'farbe'),cube([11.7,5.4,7.4],[12.5,8,8.6],'farbe'),cube([10.6,8,7.4],[12.5,8.8,8.6],'farbe')]
model('kaffee',mug,G(1.1,(30,215,0),(0,.8,0)))
model('energy',[cube([5.9,2.4,5.9],[10.1,10.8,10.1],'dose'),cube([6.2,1.9,6.2],[9.8,2.4,9.8],'metall'),cube([6.2,10.8,6.2],[9.8,11.4,9.8],'metall'),cube([7.4,11.4,6.8],[8.6,11.6,9],'metall')],UG)
model('chips',[cube([4.9,2.6,6.9],[11.1,10.4,9.1],'tuete'),cube([5.4,3.4,6.5],[10.6,9.6,9.5],'tuete'),cube([4.9,1.9,7.7],[11.1,2.6,8.3],'metall'),cube([6,10.4,7.2],[8.2,11.6,7.8],'chip'),cube([7.8,10.4,8],[10.1,12,8.6],'chip')],UG)
model('chips_mund',[cube([6.2,7.7,6],[9.8,8.2,10.4],'chip'),cube([5.7,7.9,6.6],[6.2,8.5,9.8],'chip'),cube([9.8,7.9,6.6],[10.3,8.5,9.8],'chip')])
def hoop(y,m='farbe'):
    return [cube([6.2,y,7.7],[9.8,y+.6,8.3],m),cube([6.2,y+3.6,7.7],[9.8,y+4.2,8.3],m),cube([5.6,y+.6,7.7],[6.2,y+3.6,8.3],m),cube([9.8,y+.6,7.7],[10.4,y+3.6,8.3],m),cube([6.2,y+.6,7.92],[9.8,y+3.6,8.08],'seife',9)]
model('pusteblasen',[cube([5.6,1.6,5.6],[10.4,7.4,10.4],'farbe'),cube([5.5,3,5.5],[10.5,5.8,10.5],'seife'),cube([6.5,7.4,6.5],[9.5,8.4,9.5],'schwarz'),cube([7.7,8.4,7.7],[8.3,10.2,8.3],'farbe')]+hoop(10.2),G(.95,(15,30,0),(0,0,0)))
model('pusteblasen_mund',hoop(6)+[cube([7.7,.5,7.7],[8.3,6,8.3],'farbe')])
M={'textures':{'t':'rauchen:item/regenbogen','particle':'rauchen:item/regenbogen'},'gui_light':'front','elements':[{'from':[0,0,8],'to':[16,8,8],'light_emission':15,'shade':False,'faces':{f:{'uv':[0,0,16,16],'texture':'#t'} for f in('north','south')}}]}
json.dump(M,open(R+'models/item/regenbogen.json','w'),indent=1); json.dump({'model':{'type':'minecraft:model','model':'rauchen:item/regenbogen'}},open(R+'items/regenbogen.json','w'),indent=1)
# --- Partikel ---
for k in range(4):
    p=Image.new('RGBA',(16,16)); bl=[(8,8,4.6)]+[(8+3.6*math.cos(a+k),8+3.6*math.sin(a+k),random.uniform(2.2,3.6)) for a in [i*1.05 for i in range(6)]]
    for y in range(16):
        for x in range(16):
            d=max(r-math.hypot(x+.5-cx,y+.5-cy) for cx,cy,r in bl)
            if d>0:
                g=[214,232,246,255][min(3,int(d*1.1))]-(18 if y>9 and random.random()<.5 else 0)
                p.putpixel((x,y),(g,g,g,[105,165,215,235][min(3,int(d*1.1))]))
    p.save(R+f'textures/particle/rauch_{k}.png')
p=Image.new('RGBA',(32,32))
for y in range(32):
    for x in range(32):
        a=math.atan2(y-15.5,x-15.5); d=abs(math.hypot(x-15.5,y-15.5)-(11.3+.25*math.sin(a*3)))
        if d<3:
            g=255-int(d*14)-(16 if y>16 else 0); p.putpixel((x,y),(g,g,g,[245,200,95][int(d)]))
p.save(R+'textures/particle/ring.png')
def bits(name,rows,pal):
    p=Image.new('RGBA',(8,8))
    for y,r in enumerate(rows):
        for x,c in enumerate(r):
            if c in pal:p.putpixel((x,y),pal[c])
    p.save(R+f'textures/particle/{name}.png')
bits('asche',['','  ab','  bba',' abbc','  cb','   c'],{'a':(176,173,170,255),'b':(128,126,125,255),'c':(84,82,84,255)})
bits('funke',['','   a','  aba',' abcba','  aba','   a'],{'a':(255,120,24,170),'b':(255,176,60,255),'c':(255,246,206,255)})
bits('glitzer',['','   a','   a',' aabaa','   a','   a'],{'a':(255,255,255,190),'b':(255,255,255,255)})
bits('kruemel',['',' ab',' bba','  ab'],{'a':(214,214,214,255),'b':(255,255,255,255)})
def aroma(i,rows,**pal): bits(f'aroma_{i}',rows,{k:tuple(int(v[j:j+2],16) for j in(0,2,4))+(255,) for k,v in pal.items()})
aroma(1,['  gGg',' rrgrr',' rwrrwr',' rrrrrr','  rwrr','   rr'],g='5CC04A',G='3E9A34',r='F0405E',w='FFE08A')
aroma(2,['     gg','  g ggG',' gggGg',' gGgg','  gg g',' g'],g='6FE3B0',G='2FA97C')
aroma(3,['','  bbb',' bBwbb',' bbbbB',' bBbbb','  bBb'],b='5A6CF0',B='3A46B8',w='C8D0FF')
aroma(4,['','  yyyy',' ywyyy',' yyywyy',' yywyyy','  yyyy'],y='FFE04A',w='FFF8C8')
aroma(5,['','gggggggg','gwwwwwwg',' wrsrrw','  wrrw','   ww'],g='4AA83C',w='D8F8B8',r='FF5A68',s='3A2226')
p=Image.new('RGBA',(16,16))
for y in range(16):
    for x in range(16):
        d=math.hypot(x-7.5,y-7.5)
        if d<7.4: p.putpixel((x,y),(255,255,255,210) if d>6.3 else (255,255,255,40 if d<4.5 else 80))
for x,y in((4,4),(5,4),(4,5),(5,3),(3,5),(11,11)): p.putpixel((x,y),(255,255,255,255))
p.save(R+'textures/particle/blase.png')
# --- Bildfilter: Shader-Stufen ---
os.makedirs(R+'post_effect',exist_ok=True)
for k in range(1,13):
    P=lambda sh,i,o,u:{'vertex_shader':'minecraft:core/screenquad','fragment_shader':sh,'inputs':[{'sampler_name':'In','target':i,'bilinear':True}],'output':o,'uniforms':u}
    json.dump({'targets':{'swap':{}},'passes':[P('rauchen:post/high','minecraft:main','swap',{'HighConfig':[{'name':'Amount','type':'float','value':round(k/12,4)}]}),
      P('minecraft:post/blit','swap','minecraft:main',{'BlitConfig':[{'name':'ColorModulate','type':'vec4','value':[1.0,1.0,1.0,1.0]}]})]},open(R+f'post_effect/high_{k}.json','w'),indent=1)
for k in range(1,13):
    In=lambda n,t:{'sampler_name':n,'target':t,'bilinear':True}
    B=lambda i,o:{'vertex_shader':'minecraft:core/screenquad','fragment_shader':'minecraft:post/blit','inputs':[In('In',i)],'output':o,'uniforms':{'BlitConfig':[{'name':'ColorModulate','type':'vec4','value':[1.0,1.0,1.0,1.0]}]}}
    json.dump({'targets':{'swap':{},'last':{'persistent':True}},'passes':[{'vertex_shader':'minecraft:core/screenquad','fragment_shader':'rauchen:post/zeitlupe','inputs':[In('In','minecraft:main'),In('Last','last')],'output':'swap',
      'uniforms':{'HighConfig':[{'name':'Amount','type':'float','value':round(k/12,4)}]}},B('swap','last'),B('swap','minecraft:main')]},open(R+f'post_effect/zeitlupe_{k}.json','w'),indent=1)
# --- Schachtel (226x222) ---
W,H=226,222; g=Image.new('RGBA',(256,256)); d=ImageDraw.Draw(g)
def bev(x0,y0,x1,y1,c,h,s):
    d.rectangle([x0,y0,x1,y1],fill=c); d.line([x0,y0,x1,y0],fill=h);d.line([x0,y0,x0,y1],fill=h);d.line([x0,y1,x1,y1],fill=s);d.line([x1,y0,x1,y1],fill=s)
O=(40,14,18,255); RD=(142,30,40,255)
d.rectangle([2,0,W-3,H-1],fill=O); d.rectangle([0,2,W-1,H-3],fill=O)
bev(3,3,W-4,H-4,RD,(196,62,66,255),(96,18,28,255))
for x in range(6,W-6):
    for y in (range(6,34)):
        if (x+y)%8==0 or (x-y)%8==0: d.point([x,y],fill=(128,24,34,255))
bev(6,34,W-7,37,(233,196,106,255),(255,232,160,255),(176,128,54,255))
# Silberfolie mit gezacktem Rand
for x in range(8,W-8):
    top=39+(abs(x%8-4)//2); d.line([x,top,x,46],fill=(206+(x*7%5)*8,)*2+(218+(x*7%5)*7,255))
bev(8,45,W-9,H-9,(238,224,196,255),(252,244,226,255),(196,174,136,255))
for i in range(700):
    x,y=random.randint(10,W-11),random.randint(48,H-12); d.point([x,y],fill=random.choice([(232,216,186,255),(244,232,208,255)]))
d.line([24,144,W-25,144],fill=(208,186,148,255))
for cx in(10,W-15):
    for cy in(8,24): d.rectangle([cx+1,cy,cx+3,cy+4],fill=(233,196,106,255)); d.rectangle([cx,cy+1,cx+4,cy+3],fill=(233,196,106,255)); d.point([cx+2,cy+2],fill=(142,30,40,255))
g.save(R+'textures/gui/schachtel.png')
# Fach und Knöpfe
g=Image.new('RGBA',(128,128)); d=ImageDraw.Draw(g)
bev(0,0,37,37,(88,56,46,255),(52,30,26,255),(150,108,84,255)); d.rectangle([1,1,36,36],outline=(66,40,34,255)); d.rectangle([2,2,35,35],fill=(112,76,60,255))
for k in range(60): d.point([random.randint(3,34),random.randint(3,34)],fill=(103,69,54,255))
for y,(c,h,k) in ((40,((124,30,38,255),(176,62,64,255),(84,18,26,255))),(60,((168,44,52,255),(233,196,106,255),(176,128,54,255)))):
    d.rectangle([1,y,96,y+17],fill=O); d.rectangle([0,y+1,97,y+16],fill=O); bev(1,y+1,96,y+16,c,h,k)
g.save(R+'textures/gui/teile.png')
g=Image.new('RGBA',(128,64)); d=ImageDraw.Draw(g)
for k,(c,h,s) in enumerate([((88,24,32,235),(150,48,54,255),(56,12,20,255)),((160,40,48,250),(233,196,106,255),(176,128,54,255))]):
    y=k*26; d.rectangle([1,y,76,y+25],fill=O); d.rectangle([0,y+1,77,y+24],fill=O); bev(2,y+2,75,y+23,c,h,s)
g.save(R+'textures/gui/emote.png')
# --- Radio (300x206) ---
W,H=300,206; g=Image.new('RGBA',(512,256)); d=ImageDraw.Draw(g)
d.rectangle([2,0,W-3,H-1],fill=O); d.rectangle([0,2,W-1,H-3],fill=O)
bev(3,3,W-4,H-4,(58,60,70,255),(112,116,130,255),(32,33,40,255))
for x in range(6,W-6):
    for y in range(6,H-6):
        if x%4==0 and y%4==(x//4%2)*2: d.point([x,y],fill=(46,48,57,255))
bev(5,5,W-6,34,RD,(196,62,66,255),(96,18,28,255))
bev(12,10,W-13,29,(14,34,30,255),(8,18,16,255),(60,84,78,255))
for y in range(12,29,2): d.line([13,y,W-14,y],fill=(17,41,36,255))
for x0,x1 in((8,106),(110,W-9)): bev(x0,39,x1,164,(30,31,38,255),(18,19,24,255),(84,88,100,255))
bev(5,168,W-6,H-6,(74,77,88,255),(112,116,130,255),(40,42,50,255))
g.save(R+'textures/gui/radio.png')
# --- Sprachen ---
de={'key.rauchen.rauchen':'Rauchen (halten = ziehen)','key.rauchen.schachtel':'Schachtel öffnen','key.rauchen.emotes':'Emotes','key.category.rauchen.rauchen':'Rauchen',
'rauchen.an.wegwerfen':'%s halten = ziehen, Schleichen + %s = wegschnippen','rauchen.an.einstecken':'%s halten = ziehen, Schleichen + %s = einstecken','rauchen.leer':'Aufgeraucht',
'rauchen.schachtel':'Schachtel','rauchen.emotes':'Emotes',
**{'rauchen.sorte.'+k:v for k,v in dict(zigarette='Zigarette',zigarre='Zigarre',pfeife='Pfeife',vape='Vape',shisha='Shisha',joint='Joint',bong='Bong',drachenpfeife='Drachenpfeife',seifenblasen='Seifenblasen-Pfeife').items()},
**{'rauchen.emote.'+k:v for k,v in dict(winken='Winken',dab='Dab',jubeln='Jubeln',facepalm='Facepalm',tanzen='Tanzen',sitzen='Sitzen',salutieren='Salutieren',chillen='Chillen').items()}}
en={'key.rauchen.rauchen':'Smoke (hold = drag)','key.rauchen.schachtel':'Open smoke box','key.rauchen.emotes':'Emotes','key.category.rauchen.rauchen':'Smoking',
'rauchen.an.wegwerfen':'Hold %s = drag, sneak + %s = flick away','rauchen.an.einstecken':'Hold %s = drag, sneak + %s = put away','rauchen.leer':'Burned out',
'rauchen.schachtel':'Smoke box','rauchen.emotes':'Emotes',
**{'rauchen.sorte.'+k:v for k,v in dict(zigarette='Cigarette',zigarre='Cigar',pfeife='Pipe',vape='Vape',shisha='Hookah',joint='Joint',bong='Bong',drachenpfeife='Dragon Pipe',seifenblasen='Bubble Pipe').items()},
**{'rauchen.emote.'+k:v for k,v in dict(winken='Wave',dab='Dab',jubeln='Cheer',facepalm='Facepalm',tanzen='Dance',sitzen='Sit',salutieren='Salute',chillen='Chill').items()}}
for i,(a,b) in enumerate([('Haben Creeper eigentlich Knie?','Do creepers have knees?'),('Boah, ich könnte jetzt 64 Kekse essen.','I could eat 64 cookies right now.'),('Das Gras ist heute irgendwie grüner.','The grass looks extra green today.'),('Warte. Was wollte ich nochmal?','Wait. What was I doing?'),('Die Wolken sind auch nur Blöcke, Mann.','Clouds are just blocks, man.'),('Hat das Schaf mich gerade angeguckt?','Did that sheep just look at me?'),('Alles ist so schön eckig.','Everything is so beautifully square.'),('Wer hat an der Sonne gedreht?','Who moved the sun?')]):
    de[f'rauchen.gedanke.{i}']=a; en[f'rauchen.gedanke.{i}']=b
def both(k,a,b): de['rauchen.'+k]=a; en['rauchen.'+k]=b
for k,a,b in [
 ('floss','Floss','Floss'),('roboter','Roboter','Robot'),('disco','Disco','Disco'),('kasatschok','Kasatschok','Kazotsky'),('huhn','Hühnertanz','Chicken'),('headbangen','Headbangen','Headbang'),('wurm','Wurm','Worm'),('luftgitarre','Luftgitarre','Air guitar'),('lachen','Lachflash','Laugh'),('weinen','Weinen','Cry'),('wuetend','Wütend','Angry'),('zittern','Zittern','Shiver'),('denken','Denken','Think'),('achselzucken','Ratlos','Shrug'),('klatschen','Klatschen','Clap'),('schlafen','Schlafen','Sleep'),('zeigen','Zeigen','Point'),('verbeugen','Verbeugen','Bow'),('angeben','Angeben','Flex'),('luftkuss','Luftkuss','Blow kiss'),('herz','Herz','Heart'),('zombie','Zombie','Zombie'),('meditieren','Meditieren','Meditate'),('boxen','Boxen','Box'),('liegestuetze','Liegestütze','Push-ups'),('hampelmann','Hampelmann','Jacks'),('salto','Salto','Backflip'),('handstand','Handstand','Handstand'),('high_five','High Five','High five'),('umarmen','Umarmen','Hug'),('antrag','Antrag','Propose'),('ja','Ja!','Yes!')]: both('emote.'+k,a,b)
for i,(a,b) in enumerate([('Klassiker','Classics'),('Tänze','Dances'),('Gefühle','Feelings'),('Gesten','Gestures'),('Zu zweit & Sport','Duo & sports')]): both(f'emotes.seite.{i}',a,b)
for k,a,b in [('high_five','%s will ein High Five. %s = einschlagen','%s wants a high five. %s = hit it'),('umarmen','%s will dich umarmen. %s = mitmachen','%s wants to hug you. %s = hug back'),('antrag','%s macht dir einen Antrag! %s = Ja','%s is proposing to you! %s = yes'),
 ('ja','%s hat Ja gesagt!','%s said yes!'),('ja_gesagt','Du hast Ja gesagt!','You said yes!'),('stehen_gelassen','Keine Antwort ...','No answer ...')]: both('zu_zweit.'+k,a,b)
de['key.rauchen.radio']='Radio'; en['key.rauchen.radio']='Radio'; de['key.rauchen.pinkeln']='Pinkeln'; en['key.rauchen.pinkeln']='Pee'
de['key.rauchen.teilen']='Teilen / annehmen'; en['key.rauchen.teilen']='Share / accept'
for k,a,b in [('ring','Jetzt loslassen: %s!','Release now: %s!'),('trick.riesenblase','Riesenblase','Giant bubble'),('an.snack','%s halten = genießen, Schleichen + %s = einstecken','Hold %s = enjoy, sneak + %s = put away'),
 ('reiter.rauchen','Rauchen','Smoke'),('reiter.snacks','Ohne Rauch','Smoke-free'),
 ('sorte.pusteblasen','Seifenblasen','Soap Bubbles'),('sorte.lolli','Lolli','Lollipop'),('sorte.kaugummi','Kaugummi','Bubble Gum'),('sorte.kaffee','Kaffee','Coffee'),('sorte.energy','Energy-Drink','Energy Drink'),('sorte.chips','Chips','Chips'),
 ('design','Muster: %s','Pattern: %s'),('design.schlicht','Schlicht','Plain'),('design.creeper','Creeper','Creeper'),('design.enderman','Enderman','Enderman'),('design.flammen','Flammen','Flames'),('design.herzen','Herzen','Hearts'),('design.galaxie','Galaxie','Galaxy'),
 ('flavor','Aroma: %s','Flavor: %s'),('flavor.neutral','Neutral','Plain'),('flavor.erdbeere','Erdbeere','Berry'),('flavor.minze','Minze','Mint'),('flavor.blaubeere','Blaubeere','Blueb.'),('flavor.zitrone','Zitrone','Lemon'),('flavor.melone','Melone','Melon'),
 ('trick','Trick: %s','Trick: %s'),('trick.ringe','Rauchringe','Rings'),('trick.doppelringe','Doppelringe','Twin rings'),('trick.ring_durch_ring','Ring im Ring','Ring in ring'),('trick.drache','Drache','Dragon'),
 ('trip','Trip: %s','Trip: %s'),('trip.zufall','Zufall','Random'),('trip.farben','Farben','Colors'),('trip.zeitlupe','Zeitlupe','Slow-mo'),('trip.regenbogen','Regenbogen','Rainbow'),('trip.tanz','Blocktanz','Dancing'),
 ('radio','Radio','Radio'),('radio.aus','Such dir einen Song aus','Pick a song'),('radio.laeuft','Radio: %s','Radio: %s'),('radio.kaputt','Das Radio kann das nicht abspielen: %s','The radio can\'t play this: %s'),
 ('radio.hoert','%1$s macht Musik an: %2$s','%1$s plays music: %2$s'),('radio.allein','Radio: %s (nur du hörst es: Server ohne Mod, Sprachchat nicht bereit)','Radio: %s (only you hear it: no mod on the server, voice chat not ready)'),
 ('radio.ordner_neu','+ Musikordner','+ Music folder'),('radio.leer.1','Noch keine Musik','No music yet'),('radio.leer.2','Klick links auf "+ Musikordner"','Click "+ Music folder" on the left'),('radio.leer.3','oder zieh einen Ordner ins Fenster.','or drop a folder on the window.'),('radio.leer.4','MP3, FLAC, OGG und WAV gehen.','MP3, FLAC, OGG and WAV work.'),
 ('radio.keine_songs','Hier ist nichts zum Abspielen','Nothing to play here'),('radio.sucht','Suche Musik ...','Looking for music ...'),('radio.waehlen','Musikordner für das Radio auswählen','Choose a music folder for the radio'),
 ('radio.herstellen','Hierher','Move here'),('radio.stop','Aus','Off'),('radio.zufall','Zufall','Shuffle'),('radio.laut','Laut: %s%%','Vol: %s%%'),
 ('drehen.an','Selbst drehen: an','Roll it: on'),('drehen.aus','Selbst drehen: aus','Roll it: off'),('drehen.0','%s = Gras drauflegen','%s = add the weed'),('drehen.1','%s = zusammenrollen','%s = roll it up'),('drehen.2','%s = anlecken und zukleben','%s = lick and seal'),
 ('teilen.niemand','Schau einen Mitspieler an, der die Mod auch hat','Look at a player who has the mod too'),('teilen.geht_nicht','%s kann man nicht weitergeben','You can\'t pass this: %s'),
 ('teilen.angeboten','Du reichst %s an %s','You offer %s to %s'),('teilen.feuer_angeboten','Du bietest %s Feuer an','You offer %s a light'),('teilen.angenommen','%s nimmt an','%s accepts'),('teilen.keine_antwort','Niemand hat zugegriffen','Nobody took it'),
 ('teilen.nimm','%s reicht dir: %s. %s = nehmen','%s offers you: %s. %s = take'),('teilen.nimm_feuer','%s gibt dir Feuer. %s = annehmen','%s offers you a light. %s = accept'),('teilen.shisha','%s = an der Shisha mitrauchen','%s = join the hookah')]: both(k,a,b)
assert de.keys()==en.keys()
for a,b in(('de_de',de),('en_us',en)): json.dump(b,open(R+f'lang/{a}.json','w',encoding='utf8'),ensure_ascii=False,indent=1)
# --- Icon ---
ic=Image.new('RGBA',(32,32)); d=ImageDraw.Draw(ic)
d.rectangle([1,0,30,31],fill=O); d.rectangle([0,1,31,30],fill=O); d.rectangle([2,2,29,29],fill=RD); d.rectangle([2,25,29,26],fill=(233,196,106,255))
for i in range(17):
    x,y=6+i,22-i
    c=[(214,143,68,255)]*5+[(242,238,228,255)]*10+[(255,92,18,255),(120,118,117,255)]
    for o,k in((0,1),(1,.92),(2,.8)):
        ic.putpixel((x+o,y),tuple(int(v*k) for v in c[i][:3])+(255,)); ic.putpixel((x+o,y+1),tuple(int(v*k*.94) for v in c[i][:3])+(255,))
for x,y in((25,4),(26,4),(24,3),(27,5),(26,6),(25,7)): ic.putpixel((x,y),(230,228,226,220))
ic.resize((128,128),0).save(R+'icon.png')
