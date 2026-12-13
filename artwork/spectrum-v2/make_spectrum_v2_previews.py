from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
import json, shutil
B=Path(__file__).resolve().parent;J=B/'DFramework_Spectrum_Jewels_v2';F=B/'DFramework_Spectrum_Icons_v2';C=['cyan','amber','emerald','ruby']
js=json.loads((J/'manifest.json').read_text())['icons'];fs=json.loads((F/'manifest.json').read_text())['icons']
font=lambda s,b=False:ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans'+('-Bold' if b else '')+'.ttf',s)
for root in [J,F]:(root/'previews').mkdir(exist_ok=True)
def canvas(w,h,dark,title,sub):
 bg='#1B2733' if dark else '#F2F5F8';fg='#F0F5F8' if dark else '#243B50';muted='#A5B9CB' if dark else '#587083';im=Image.new('RGB',(w,h),bg);d=ImageDraw.Draw(im);d.text((22,15),title,font=font(25,True),fill=fg);d.text((22,50),sub,font=font(13),fill=muted);return im,d,fg,muted

def paste(im,p,x,y):
 ic=Image.open(p);im.paste(ic,(x,y),ic)
for dark in [False,True]:
 theme='dark' if dark else 'light'
 im,d,fg,muted=canvas(790,115+len(js)*70,dark,'Spectrum Jewels v2 — colour matrix','All 34 identities • native 48 px • four interchangeable colours')
 for i,c in enumerate(C):d.text((260+i*130,86),c.title(),font=font(14,True),fill=fg,anchor='mt')
 for r,item in enumerate(js):
  y=110+r*70;n=item['id'];d.text((22,y+24),n,font=font(14),fill=fg,anchor='lm')
  for i,c in enumerate(C):paste(im,J/'png/48'/f'{n}-{c}.png',236+i*130,y)
 im.save(J/'previews'/f'colour-matrix-{theme}.png')
 # All 136 at 48 px, eight columns, labels kept short and wrapped if needed.
 im,d,fg,muted=canvas(1100,86+17*94,dark,'Spectrum Jewels v2 — Outlook bar scale','136 colour variants • 48 × 48 actual pixels')
 for i,item in enumerate(js):
  for k,c in enumerate(C):
   idx=i*4+k;x=20+(idx%8)*133;y=85+(idx//8)*94;n=item['id'];paste(im,J/'png/48'/f'{n}-{c}.png',x+42,y)
   d.text((x+66,y+52),n,font=font(10),fill=fg,anchor='mt');d.text((x+66,y+66),c,font=font(10),fill=muted,anchor='mt')
 im.save(J/'previews'/f'outlook-48-{theme}.png')
 # Every new flat icon, grouped, 32 px in all four colours.
 new=[x for x in fs if x['state']=='new']; groups=list(dict.fromkeys(x['group'] for x in new));h=104+len(groups)*36+len(new)*48
 im,d,fg,muted=canvas(750,h,dark,'Spectrum Collection v2 — new icons','42 new identities • 32 × 32 actual pixels • all four accent colours')
 for i,c in enumerate(C):d.text((305+i*110,83),c.title(),font=font(13,True),fill=fg,anchor='mt')
 y=105
 for g in groups:
  d.text((22,y+4),g,font=font(16,True),fill=fg);y+=36
  for item in [x for x in new if x['group']==g]:
   n=item['id'];d.text((24,y+16),n,font=font(13),fill=fg,anchor='lm')
   for i,c in enumerate(C):paste(im,F/'png'/theme/'32'/f'{n}-{c}.png',289+i*110,y)
   y+=48
 im.save(F/'previews'/f'new-icons-32-{theme}.png')
 # All flat icons at real 16px. Two columns of rows, four variants per identity.
 rows=(len(fs)+1)//2;im,d,fg,muted=canvas(990,100+rows*28,dark,'Spectrum Collection v2 — actual menu size','All 93 identities • 16 × 16 actual pixels • no enlargement')
 for k in range(2):
  for i,c in enumerate(C):d.text((k*490+265+i*55,83),c[:3],font=font(11,True),fill=fg,anchor='mt')
 for i,item in enumerate(fs):
  k=i//rows;r=i%rows;x=20+k*490;y=100+r*28;n=item['id'];d.text((x,y+8),n,font=font(12),fill=fg,anchor='lm')
  for q,c in enumerate(C):paste(im,F/'png'/theme/'16'/f'{n}-{c}.png',x+237+q*55,y)
 im.save(F/'previews'/f'all-icons-16-{theme}.png')
# All 34 home colours, 96px on one contact sheet.
im,d,fg,muted=canvas(1040,90+6*140,False,'Spectrum Jewels v2 — one family','22 original jewels + 12 new modules • home colours • 96 px')
for i,item in enumerate(js):
 x=20+(i%6)*166;y=90+(i//6)*140;n=item['id'];paste(im,J/'png/96'/f'{n}.png',x+35,y);d.text((x+83,y+100),item['label'],font=font(12,True),fill=fg,anchor='mt');d.text((x+83,y+117),item['state'],font=font(11),fill=muted,anchor='mt')
im.save(J/'previews'/'home-colours.png')
# Compact selection for chat, showing new module colour variants.
im,d,fg,muted=canvas(900,440,False,'Spectrum Jewels — mix and match','The same symbols, four glass colours • 64 px')
for r,n in enumerate(['os-commander','port-watch','certificate-inspector','d-server']):
 y=82+r*84;d.text((22,y+32),next(x['label'] for x in js if x['id']==n),font=font(15,True),fill=fg,anchor='lm')
 for i,c in enumerate(C):paste(im,J/'png/64'/f'{n}-{c}.png',250+i*150,y)
im.save(J/'previews'/'colour-sampler.png')
# Compact grouped new flat overview, both themes with home colours and 16px samples.
im,d,fg,muted=canvas(1050,100+7*106,False,'Spectrum Collection — new utility icons','42 new icons • 32 px light and dark • 16 px menu sample')
for i,item in enumerate([x for x in fs if x['state']=='new']):
 x=18+(i%6)*170;y=92+(i//6)*106;n=item['id'];paste(im,F/'png/light/32'/f'{n}.png',x+25,y);d.rounded_rectangle((x+65,y-3,x+105,y+37),radius=5,fill='#273746');paste(im,F/'png/dark/32'/f'{n}.png',x+69,y+1);paste(im,F/'png/light/16'/f'{n}.png',x+117,y+9);d.text((x+80,y+48),n,font=font(12),fill=fg,anchor='mt')
im.save(F/'previews'/'new-utility-overview.png')
