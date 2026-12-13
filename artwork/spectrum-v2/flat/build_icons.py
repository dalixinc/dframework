from pathlib import Path
import json, zipfile, io
import cairosvg
from PIL import Image, ImageDraw, ImageFont
ROOT=Path(__file__).resolve().parent
PALETTE={'red':'#F04450','yellow':'#F5C542','green':'#48C774','cyan':'#22C9E8'}
THEMES={
'light':{'ink':'#243B50','mark':'#243B50','paper':'#F8FBFD','soft':'#E2EBF2','muted':'#70879B','red':'#F04450','yellow':'#F5C542','green':'#48C774','cyan':'#22C9E8'},
'dark':{'ink':'#D9E7F2','mark':'#243B50','paper':'#273746','soft':'#394D60','muted':'#91A8BB','red':'#FF6671','yellow':'#FFD35B','green':'#59D78A','cyan':'#44D9F3'}}
# Original geometry. All glyphs use the same 32-unit coordinate system.
def rect(x,y,w,h,f='paper',r=2,s='ink',sw=2): return f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{r}" fill="{f}" stroke="{s}" stroke-width="{sw}"/>'
def circle(x,y,r,f='paper',s='ink',sw=2): return f'<circle cx="{x}" cy="{y}" r="{r}" fill="{f}" stroke="{s}" stroke-width="{sw}"/>'
def path(d,f='none',s='ink',sw=2): return f'<path d="{d}" fill="{f}" stroke="{s}" stroke-width="{sw}"/>'
def line(x,y,X,Y,s='ink',sw=2): return path(f'M{x} {y}L{X} {Y}',s=s,sw=sw)
def poly(points,f='paper',s='ink',sw=2): return f'<polygon points="{points}" fill="{f}" stroke="{s}" stroke-width="{sw}"/>'
def badge(x,y,color,mark): return circle(x,y,6,color)+path(mark,s='mark',sw=1.8)
def grid4(x=4,y=4): return ''.join(rect(x+13*(i%2),y+13*(i//2),11,11,c,2) for i,c in enumerate(['cyan','green','yellow','red']))
I={}
def add(name,label,group,body): I[name]=(label,group,body)
# Module navigation
add('controls','Controls','Navigation',rect(3,3,26,26,'paper',4)+line(8,10,24,10)+line(8,16,24,16)+line(8,22,24,22)+rect(10,7,5,6,'cyan',1.5)+rect(19,13,5,6,'yellow',1.5)+rect(13,19,5,6,'green',1.5))
add('fields','Fields','Navigation',rect(3,5,26,22,'paper',3)+rect(7,9,18,6,'soft',1)+line(10,12,16,12)+rect(7,19,5,5,'green',1)+path('M8 21.5l1.5 1.5 3-4',s='mark',sw=1.5)+line(16,21.5,24,21.5))
add('toasts','Toasts','Navigation',path('M5 5H27Q29 5 29 7V20Q29 22 27 22H15L8 28V22H5Q3 22 3 20V7Q3 5 5 5Z','paper')+circle(9,12,3,'yellow')+line(15,10,24,10)+line(15,15,22,15))
add('table','Table','Navigation',rect(3,4,26,24,'paper',3)+path('M3 11V7Q3 4 6 4H26Q29 4 29 7V11Z','cyan')+line(12,11,12,28)+line(21,11,21,28)+line(3,19,29,19)+rect(13,20,7,7,'green',0,'none'))
add('notes','Notes','Navigation',path('M6 3H20L26 9V27Q26 29 24 29H6Q4 29 4 27V5Q4 3 6 3Z','paper')+path('M20 3V9H26','yellow')+line(9,12,20,12)+line(9,17,20,17)+line(9,22,16,22)+poly('18,24 26,16 29,19 21,27 17,28','yellow'))
add('users','Users','Navigation',circle(12,10,5,'cyan')+path('M3 27V24Q3 17 12 17Q21 17 21 24V27Z','cyan')+circle(23,9,4,'green')+path('M22 16Q29 16 29 22V25H24V23Q24 19 22 16Z','green'))
add('theme','Theme','Navigation',path('M16 3C8 3 3 9 3 16S9 29 16 29C20 29 22 26 20 23C18 20 20 18 23 18H25C28 18 29 15 28 12C26 6 22 3 16 3Z','paper')+circle(10,11,2.7,'red')+circle(17,8,2.7,'yellow')+circle(23,12,2.7,'green')+circle(9,19,2.7,'cyan'))
add('app-manager','App Manager','Navigation',grid4())
add('dns-dig','DNS Dig','Navigation',circle(13,13,10,'paper')+path('M3 13H23M13 3C7 7 7 19 13 23M13 3C19 7 19 19 13 23M5 8H21M5 18H21',s='muted',sw=1.4)+circle(20,20,6,'cyan')+circle(20,20,3,'paper','ink',1.4)+path('M24 24L29 29',s='ink',sw=3))
add('git-browser','Git Browser','Navigation',path('M8 7V25M8 17C8 10 23 20 23 7',s='ink',sw=2.5)+circle(8,6,4,'cyan')+circle(8,26,4,'cyan')+circle(23,6,4,'green')+circle(23,16,3,'yellow'))
add('time-in-java','Time in Java','Navigation',circle(16,16,13,'paper')+path('M16 3A13 13 0 0 1 29 16H16Z','cyan','none')+circle(16,16,13,'none')+path('M16 8V16L22 20',s='ink',sw=2.4)+circle(16,16,1.5,'yellow','ink',1)+line(16,25,16,27)+line(5,16,7,16))
add('about','About DFramework','Navigation',circle(16,16,13,'cyan')+circle(16,9,1.7,'mark','none')+path('M16 14V23M13 23H19M13 14H16',s='mark',sw=2.6))
add('showcase','Showcase','Navigation',rect(3,4,26,24,'paper',3)+path('M3 11H29',s='ink')+circle(7,7.5,1,'red','none')+circle(11,7.5,1,'yellow','none')+circle(15,7.5,1,'green','none')+rect(7,15,7,9,'cyan',1)+rect(18,15,7,3,'green',1)+rect(18,21,7,3,'yellow',1))
add('tracker','Tracker 2','Navigation',rect(5,5,22,24,'paper',3)+rect(10,3,12,6,'cyan',2)+path('M9 14l2 2 4-4M9 22l2 2 4-4',s='green',sw=2.7)+line(18,14,23,14)+line(18,22,23,22))
add('admin','Admin','Navigation',path('M16 3L28 8V16Q28 24 16 29Q4 24 4 16V8Z','cyan')+circle(16,13,4,'paper')+path('M9 22V21Q9 17 16 17Q23 17 23 21V22Z','paper'))
add('plugins','Plugins','Navigation',path('M8 4H15V9C15 12 20 12 20 9V4H27V13H23C19 13 19 19 23 19H27V28H18V24C18 20 12 20 12 24V28H5V19H9C13 19 13 13 9 13H5V7Q5 4 8 4Z','green'))
add('dframework','DFramework','Navigation',path('M5 3H15Q29 3 29 16Q29 29 15 29H5Z','paper')+path('M10 8H15Q23 8 23 16Q23 24 15 24H10Z','cyan')+path('M5 5V11',s='red',sw=3)+path('M5 12V17',s='yellow',sw=3)+path('M5 18V23',s='green',sw=3)+path('M5 24V28',s='cyan',sw=3))
# Common actions
add('new','New','Actions',path('M6 3H20L26 9V27Q26 29 24 29H6Q4 29 4 27V5Q4 3 6 3Z','paper')+path('M20 3V9H26','cyan')+badge(22,22,'green','M19 22H25M22 19V25'))
add('open','Open','Actions',path('M3 9V6H13L17 10H27V26H3Z','yellow')+path('M3 26L8 14H30L25 26Z','paper')+path('M8 14H30L25 26H3Z','yellow'))
add('save','Save','Actions',path('M4 3H23L28 8V29H4Z','cyan')+rect(9,3,13,9,'paper',0)+rect(9,18,14,11,'paper',1)+line(19,5,19,9))
add('edit','Edit','Actions',rect(4,5,22,24,'paper',2)+line(9,11,19,11)+line(9,16,15,16)+poly('12,22 25,9 29,13 16,26 11,27','yellow')+line(22,12,26,16))
add('delete','Delete','Actions',path('M7 9L9 29H23L25 9Z','red')+path('M4 8H28M12 8V4H20V8',s='ink')+path('M13 13V24M19 13V24',s='mark'))
add('copy','Copy','Actions',rect(4,3,18,22,'soft',2)+rect(10,9,18,20,'paper',2)+rect(14,13,10,4,'cyan',1)+line(14,21,24,21)+line(14,25,21,25))
add('paste','Paste','Actions',rect(5,5,22,24,'paper',3)+rect(10,3,12,6,'yellow',2)+path('M10 15H22M10 20H22M10 25H18'))
add('search','Search','Actions',circle(13,13,9,'cyan')+circle(13,13,5.5,'paper','none')+path('M20 20L28 28',s='ink',sw=4))
add('filter','Filter','Actions',path('M3 5H29L19 17V26L13 29V17Z','cyan')+line(7,9,25,9,'mark'))
add('refresh','Refresh','Actions',path('M26 12A11 11 0 0 0 6 9M6 20A11 11 0 0 0 26 23',s='ink',sw=3)+poly('29,4 29,13 20,13','cyan')+poly('3,28 3,19 12,19','green'))
add('settings','Settings','Actions',path('M13 3H19L20 7L23 9L27 8L30 13L27 16L27 19L30 22L27 27L23 26L20 28L19 30H13L12 26L9 24L5 25L2 20L5 17V14L2 11L5 6L9 7L12 5Z','soft')+circle(16,16,6,'cyan')+circle(16,16,2,'paper','none'))
add('run','Run / Start','Actions',circle(16,16,13,'green')+poly('12,9 23,16 12,23','paper'))
add('stop','Stop','Actions',circle(16,16,13,'red')+rect(10,10,12,12,'paper',1))
add('pause','Pause','Actions',circle(16,16,13,'yellow')+rect(10,9,4,14,'paper',1)+rect(18,9,4,14,'paper',1))
add('terminal','Terminal','Actions',rect(3,5,26,22,'paper',3)+path('M3 11H29')+circle(7,8,1,'red','none')+circle(11,8,1,'yellow','none')+circle(15,8,1,'green','none')+path('M8 15L13 19L8 23',s='ink',sw=2.5)+line(17,23,24,23,'cyan',3))
add('command-palette','Command Palette','Actions',rect(3,5,26,22,'paper',4)+rect(6,8,20,6,'soft',2)+path('M9 11L12 13L9 15',s='ink',sw=1.5)+line(15,11,23,11)+rect(6,18,20,5,'cyan',1))
add('lock','Lock','Actions',path('M9 14V9A7 7 0 0 1 23 9V14',s='ink',sw=3)+rect(5,13,22,16,'yellow',3)+circle(16,20,2,'mark','none')+line(16,21,16,25,'mark'))
add('unlock','Unlock','Actions',path('M9 14V9A7 7 0 0 1 23 9',s='ink',sw=3)+rect(5,13,22,16,'green',3)+circle(16,20,2,'mark','none')+line(16,21,16,25,'mark'))
add('help','Help','Actions',circle(16,16,13,'cyan')+path('M11 11Q11 6 16 6Q21 6 21 11Q21 14 16 16V19',s='mark',sw=2.5)+circle(16,24,1.6,'mark','none'))
add('success','Success','Status',circle(16,16,13,'green')+path('M9 16L14 21L23 11',s='mark',sw=3))
add('warning','Warning','Status',path('M14 4Q16 1 18 4L29 25Q31 29 27 29H5Q1 29 3 25Z','yellow')+line(16,11,16,19,'mark',3)+circle(16,24,1.6,'mark','none'))
add('error','Error','Status',circle(16,16,13,'red')+path('M10 10L22 22M22 10L10 22',s='mark',sw=3))
add('info','Information','Status',circle(16,16,13,'cyan')+circle(16,9,1.7,'mark','none')+path('M16 14V23',s='mark',sw=3))
add('network','Network','Utilities',path('M16 8V15M6 22V15H26V22',s='ink',sw=2.5)+rect(10,3,12,8,'cyan',2)+rect(2,21,8,8,'green',2)+rect(12,21,8,8,'yellow',2)+rect(22,21,8,8,'cyan',2)+line(16,15,16,21))
add('database','Database','Utilities',path('M5 8V24C5 31 27 31 27 24V8Z','cyan')+path('M5 16C5 23 27 23 27 16M5 23C5 30 27 30 27 23',s='ink',sw=1.6)+f'<ellipse cx="16" cy="8" rx="11" ry="5" fill="paper" stroke="ink" stroke-width="2"/>')
add('services','Services','Utilities',rect(4,3,24,8,'paper',2)+rect(4,12,24,8,'paper',2)+rect(4,21,24,8,'paper',2)+circle(9,7,2,'green')+circle(9,16,2,'green')+circle(9,25,2,'yellow')+path('M15 7H23M15 16H23M15 25H23'))
add('logs','Logs','Utilities',rect(5,3,22,26,'paper',3)+path('M12 9H23M12 16H23M12 23H23')+circle(9,9,1.5,'green','none')+circle(9,16,1.5,'yellow','none')+circle(9,23,1.5,'red','none'))
add('ai-explanation','AI Explanation','Utilities',path('M5 4H27Q29 4 29 6V22Q29 24 27 24H15L8 29V24H5Q3 24 3 22V6Q3 4 5 4Z','paper')+path('M16 7L18.5 13.5L25 16L18.5 18.5L16 25L13.5 18.5L7 16L13.5 13.5Z','cyan')+path('M24 6V12M21 9H27',s='yellow',sw=2.5))
add('export','Export','Actions',rect(4,11,24,18,'paper',3)+path('M16 20V3M9 10L16 3L23 10',s='ink',sw=3)+path('M8 24H24',s='green',sw=3))
add('import','Import','Actions',rect(4,11,24,18,'paper',3)+path('M16 3V20M9 13L16 20L23 13',s='ink',sw=3)+path('M8 24H24',s='cyan',sw=3))
add('window','Window','Actions',rect(3,5,26,22,'paper',3)+path('M3 12H29')+rect(6,8,3,1,'red',0,'none')+rect(11,8,3,1,'yellow',0,'none')+rect(16,8,3,1,'green',0,'none')+rect(7,16,8,7,'cyan',1))
add('folder','Folder','Utilities',path('M3 7H13L17 11H29V27H3Z','yellow')+path('M3 14H29',s='ink'))
add('file','File','Utilities',path('M6 3H20L27 10V27Q27 29 25 29H6Q4 29 4 27V5Q4 3 6 3Z','paper')+path('M20 3V10H27','cyan')+path('M9 15H22M9 20H22M9 25H18'))
add('exit','Exit','Actions',rect(4,4,17,24,'paper',2)+path('M12 16H29M23 10L29 16L23 22',s='ink',sw=3)+rect(7,7,3,18,'red',0,'none'))
OLD_IDS=tuple(I)
# New module icons: same 32-unit grid and 2-unit outline as v1.
add('port-watch','Port Watch','Navigation',rect(4,3,24,26,'paper',3)+rect(8,7,16,14,'cyan',2)+path('M10 9H22V15H19V19H13V15H10Z','paper')+path('M13 9V13M16 9V13M19 9V13',s='ink',sw=1.4)+circle(9,25,1.4,'green','none')+line(15,25,23,25))
add('certificate-inspector','Certificate Inspector','Navigation',rect(4,3,19,23,'paper',2)+path('M8 8H19M8 13H18')+path('M10 21L8 29L13 26L17 29L16 21Z','yellow')+circle(13,21,4,'yellow')+circle(23,20,6,'green')+circle(23,20,3,'paper','ink',1.4)+path('M27 24L30 28',s='ink',sw=2.8))
add('d-server','D Server','Navigation',path('M3 7H12L16 11H28V27H3Z','yellow')+path('M3 27L7 14H30L26 27Z','paper')+circle(21,20,7,'cyan')+path('M14 20H28M21 13C17 16 17 24 21 27M21 13C25 16 25 24 21 27',s='ink',sw=1.4))
add('os-commander','OS Commander','Navigation',rect(3,5,26,22,'paper',3)+line(3,11,29,11)+path('M7 15L12 19L7 23',s='ink',sw=2.5)+line(15,23,18,23)+circle(23,19,5,'cyan')+path('M23 19L26 16',s='mark',sw=1.8))
add('hacking-tools','Hacking Tools','Navigation',path('M16 3L28 8V16Q28 24 16 29Q4 24 4 16V8Z','red')+path('M21 9L17 13L20 16L24 12Q25 18 19 19L12 26L8 22L15 15Q14 10 21 9Z','paper'))
add('applet-builder','Applet Builder','Navigation',rect(3,3,26,26,'paper',3)+line(3,9,29,9)+rect(7,12,8,6,'green',1)+rect(7,21,8,5,'cyan',1)+rect(18,21,7,5,'green',1)+path('M21.5 12V18M18.5 15H24.5',s='green',sw=2.4))
add('backup','Backup','Navigation',path('M3 8V24C3 30 20 30 20 24V8Z','cyan')+path('M3 15C3 21 20 21 20 15M3 21C3 27 20 27 20 21',s='ink',sw=1.5)+'<ellipse cx="11.5" cy="8" rx="8.5" ry="4" fill="paper" stroke="ink" stroke-width="2"/>'+circle(22,21,8,'paper')+path('M26 19A5 5 0 1 0 26 24',s='ink',sw=2)+poly('23,15 28,15 28,20','red','ink',1))
phone=path('M8 3L14 8L11 13Q14 19 20 22L24 19L30 25L26 29Q23 32 15 27Q7 22 3 13Q1 7 5 4Z','paper')
add('log-call','Log Call','Navigation',phone+badge(23,9,'green','M20 9H26M23 6V12'))
add('open-call','Open Call','Navigation',phone+path('M17 3H22L24 5H30V14H17Z','yellow')+path('M17 14L19 8H31L29 14Z','yellow','ink',1.5))
add('my-calls','My Calls','Navigation',phone+circle(24,6,4,'green')+path('M17 16V14Q17 10 24 10Q31 10 31 14V16Z','green'))
add('time-sheet','Time Sheet','Navigation',rect(4,5,20,24,'paper',3)+rect(9,3,10,6,'green',2)+path('M9 14H19M9 20H16M9 25H15')+circle(23,23,8,'cyan')+circle(23,23,5.5,'paper','ink',1.3)+path('M23 19V23L26 25',s='ink',sw=1.7))
# Generic utility icons. Primary coloured shapes remain recognisable in every accent.
add('print','Print','Output and history',rect(8,3,16,9,'paper',1)+rect(3,10,26,13,'cyan',3)+rect(8,18,16,11,'paper',1)+path('M12 22H20M12 26H20',sw=1.5)+circle(24,14,1.5,'mark','none'))
add('history','History','Output and history',path('M5 12A12 12 0 1 1 6 23',s='ink',sw=2.6)+poly('2,4 2,13 11,13','cyan')+path('M16 8V16L22 20',s='ink',sw=2.5))
add('replay','Replay','Output and history',path('M6 12A12 12 0 1 1 5 23',s='ink',sw=2.6)+poly('2,4 2,13 11,13','cyan')+poly('13,10 23,16 13,22','cyan'))
add('clear','Clear','Output and history',path('M5 20L18 4L29 13L16 29H10Z','yellow')+path('M10 14L22 23M16 29H29',s='ink',sw=2))
add('undo','Undo','Output and history',path('M8 12H19Q28 12 28 21Q28 27 20 27H13',s='ink',sw=3)+poly('12,4 3,12 12,20','cyan'))
add('redo','Redo','Output and history',path('M24 12H13Q4 12 4 21Q4 27 12 27H19',s='ink',sw=3)+poly('20,4 29,12 20,20','cyan'))
add('add','Add','Common actions',circle(16,16,13,'green')+path('M9 16H23M16 9V23',s='mark',sw=3))
add('remove','Remove','Common actions',circle(16,16,13,'red')+path('M9 16H23',s='mark',sw=3))
add('close','Close','Common actions',rect(4,4,24,24,'soft',5)+path('M10 10L22 22M22 10L10 22',s='red',sw=3.5))
add('download','Download','Common actions',path('M4 20V28H28V20',s='ink',sw=2.8)+path('M13 3H19V15H25L16 24L7 15H13Z','cyan'))
add('upload','Upload','Common actions',path('M4 20V28H28V20',s='ink',sw=2.8)+path('M13 22H19V12H25L16 3L7 12H13Z','green'))
add('link','Link','Common actions',path('M12 9L16 5Q21 0 27 5Q32 11 27 16L23 20M20 23L16 27Q11 32 5 27Q0 21 5 16L9 12',s='ink',sw=3)+path('M11 21L21 11',s='cyan',sw=4))
add('favourite','Favourite','Common actions',poly('16,3 20,12 30,13 23,20 25,29 16,24 7,29 9,20 2,13 12,12','yellow'))
add('sort','Sort','Common actions',path('M8 27V5M3 10L8 5L13 10',s='ink',sw=2.5)+path('M17 8H28M17 16H25M17 24H22',s='cyan',sw=3))
add('expand','Expand','Common actions',path('M4 12V4H12M20 4H28V12M28 20V28H20M12 28H4V20',s='cyan',sw=3)+path('M4 4L12 12M28 4L20 12M28 28L20 20M4 28L12 20',s='ink',sw=2))
add('collapse','Collapse','Common actions',path('M4 4L12 12M28 4L20 12M28 28L20 20M4 28L12 20',s='ink',sw=2)+path('M4 12H12V4M20 4V12H28M28 20H20V28M12 28V20H4',s='cyan',sw=3))
add('toggle','Toggle','Common actions',rect(2,8,28,16,'green',8)+circle(22,16,6,'paper'))
add('system-info','System Info','Machine and system',rect(3,4,26,19,'paper',2)+path('M12 23V28M20 23V28M8 28H24')+circle(16,13,7,'cyan')+path('M16 12V17',s='mark',sw=2)+circle(16,9,1.2,'mark','none'))
add('cpu','CPU','Machine and system',rect(7,7,18,18,'cyan',2)+rect(12,12,8,8,'paper',1)+path('M10 3V7M16 3V7M22 3V7M10 25V29M16 25V29M22 25V29M3 10H7M3 16H7M3 22H7M25 10H29M25 16H29M25 22H29'))
add('memory','Memory','Machine and system',rect(2,8,28,16,'green',2)+''.join(rect(x,11,6,8,'paper',1,'ink',1.4) for x in (5,13,21))+path('M6 24V28M11 24V28M16 24V28M21 24V28M26 24V28',s='ink',sw=1.6))
add('disk','Disk','Machine and system',rect(4,3,24,26,'paper',3)+circle(16,14,8,'cyan')+circle(16,14,2,'paper')+path('M16 14L24 22',s='ink',sw=2.5)+circle(9,25,1.5,'green','none'))
add('graphics-card','Graphics Card','Machine and system',rect(3,7,26,18,'green',2)+circle(11,16,6,'paper')+circle(22,16,5,'paper')+path('M11 11V21M6 16H16M22 12V20M18 16H26',s='ink',sw=1.4)+path('M7 25V28H22V25',s='ink'))
add('display','Display','Machine and system',rect(3,4,26,19,'cyan',2)+path('M12 23V28M20 23V28M8 28H24')+path('M7 17L13 11L17 15L24 8',s='mark',sw=2))
add('processes','Processes','Machine and system',rect(3,4,26,24,'paper',3)+path('M8 23V17M13 23V11M18 23V15M23 23V8',s='cyan',sw=3.5))
add('packages','Packages','Machine and system',path('M3 10L16 3L29 10V24L16 30L3 24Z','yellow')+path('M3 10L16 17L29 10M16 17V30M10 6L23 13V19',s='ink'))
add('user','User','Machine and system',circle(16,10,6,'cyan')+path('M4 28V24Q4 17 16 17Q28 17 28 24V28Z','cyan'))
add('certificate','Certificate','Security',rect(5,3,22,23,'paper',2)+path('M9 8H23M9 13H21')+path('M12 22L9 29L16 26L23 29L20 22Z','yellow')+circle(16,21,5,'yellow'))
add('key','Key','Security',circle(10,11,7,'yellow')+circle(10,11,2.5,'paper')+path('M15 16L28 29L31 26L27 22L24 24L21 21L23 19L18 14Z','yellow'))
add('shield','Shield','Security',path('M16 3L28 8V16Q28 24 16 29Q4 24 4 16V8Z','green')+path('M9 16L14 21L23 11',s='mark',sw=3))
add('bug','Bug','Security',rect(9,9,14,19,'red',7)+circle(16,8,5,'paper')+path('M16 13V28M9 14L3 10M9 20H3M9 25L4 29M23 14L29 10M23 20H29M23 25L28 29',s='ink',sw=2))
add('port','Port','Security',rect(3,5,26,22,'paper',3)+path('M7 9H25V19H21V23H11V19H7Z','cyan')+path('M11 10V15M16 10V15M21 10V15',s='ink',sw=1.7))
# V2 colour variants. Preserve all neutral theme colours. Multi-accent symbols
# use shades of the selected hue to retain distinctions between adjacent parts.
SIZES=(16,24,32,48,64,96,128)
COLOURS=('cyan','amber','emerald','ruby')
KEYS={'cyan':'cyan','amber':'yellow','emerald':'green','ruby':'red'}
import re

def svg(body,theme,colour=None):
    palette=dict(THEMES[theme])
    if colour:
        primary=palette[KEYS[colour]]
        used=[k for k in ('cyan','yellow','green','red') if re.search(r'(?<=[="\s])'+k+r'(?=["\s])',body)]
        def tint(hexval,amount):
            rgb=tuple(int(hexval[i:i+2],16) for i in (1,3,5))
            return '#'+''.join(f'{round(v+(255-v)*amount) if amount>=0 else round(v*(1+amount)):02X}' for v in rgb)
        # Use the exact theme accent for the first colour, and lighter/darker
        # variants for other original accents; do not recolour neutral ink.
        for k,a in zip(used,(0,.26,-.18,.42)): palette[k]=tint(primary,a)
    for key,val in palette.items(): body=re.sub(r'(?<=[="\s])'+key+r'(?=["\s])',val,body)
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="32" height="32" viewBox="0 0 32 32"><g stroke-linejoin="round" stroke-linecap="round">{body}</g></svg>'

def main(priority=False):
    names=[n for n in I if I[n][1]=='Navigation' and n not in OLD_IDS]+['settings'] if priority else list(I)
    for theme in THEMES:
        for n in names:
            label,group,body=I[n]
            for c in ([None] if priority else [None,*COLOURS]):
                name=n if c is None else f'{n}-{c}'
                data=svg(body,theme,c)
                p=ROOT/'svg'/theme/(name+'.svg');p.parent.mkdir(parents=True,exist_ok=True);p.write_text(data)
                for size in SIZES:
                    p=ROOT/'png'/theme/str(size)/(name+'.png');p.parent.mkdir(parents=True,exist_ok=True)
                    cairosvg.svg2png(bytestring=data.encode(),write_to=str(p),output_width=size,output_height=size)
    manifest={'name':'DFramework Spectrum Collection v2','palette':{c:THEMES['light'][KEYS[c]] for c in COLOURS},'themes':THEMES,'sizes':SIZES,'icons':[{'id':n,'label':I[n][0],'group':I[n][1],'state':'existing' if n in OLD_IDS else 'new','colours':[] if priority else list(COLOURS),'plain_default':True} for n in names]}
    (ROOT/'manifest.json').write_text(json.dumps(manifest,indent=2))
if __name__=='__main__':
    import sys
    main('--priority' in sys.argv)
