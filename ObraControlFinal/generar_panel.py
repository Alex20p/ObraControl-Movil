from pathlib import Path
from PIL import Image,ImageDraw
import json,shutil
b=Path.home()/'AndroidStudioProjects/ObraControlFinal'
f=b/'flutter_app/assets'; r=b/'react_native_app/src'
groups=[
 ['Obra y avances','apartment',['Obras','Cronograma','Avance físico','Historial de avances','Evidencias','Consultas']],
 ['Almacén','inventory_2',['Materiales','Kardex','Movimientos','Solicitudes','Fichas de materiales']],
 ['Presupuesto y gastos','payments',['Presupuesto','Distribución por partida','Gastos','Reportes']],
 ['Equipo y permisos','group',['Dar acceso al equipo','Usuarios','Equipo asignado','Auditoría']],
 ['Organización','folder',['Partidas','Zonas','Categorías','Proveedores','Notificaciones']]]
roles={'ADMINISTRADOR':['Administrador',['Consultas','Solicitudes','Gastos','Dar acceso al equipo'],['Inicio','Obras','Materiales','Evidencias','Reportes']],'ALMACENERO':['Almacenero',['Movimientos','Solicitudes'],['Inicio','Materiales','Solicitudes','Kardex','Reportes']],'PROPIETARIO':['Dueño de obra',['Avance físico','Consultas'],['Inicio','Evidencias','Consultas','Reportes']]}
data=json.loads((f/'gestion.json').read_text('utf8'))
icons=dict(zip(['Inicio','Obras','Materiales','Evidencias','Reportes','Consultas','Solicitudes','Gastos','Dar acceso al equipo','Movimientos','Avance físico','Kardex'],['dashboard','apartment','inventory_2','photo_camera','bar_chart','forum','assignment','payments','person_add','swap_vert','insights','history']))
menu={}
for (role,(label,fast,tabs)),key in zip(roles.items(),'IAP'):
 allowed=[m['name'] for m in data['menu'] if key in m['roles']]+(['Materiales','Kardex'] if key!='P' else [])
 menu[role]=dict(label=label,fast=fast,tabs=tabs,groups=[dict(title='Informes' if key=='A' and i==2 else title,icon=icon,items=[x for x in items if x in allowed]) for i,(title,icon,items) in enumerate(groups) if any(x in allowed for x in items)])
sdk=Path('C:/MOVILES/flutter/bin/cache/artifacts/material_fonts')
maps=dict(line.split() for line in (sdk/'codepoints').read_text().splitlines())
names=set(icons.values())|{g[1] for g in groups}|set('account_circle notifications arrow_drop_down refresh arrow_back chevron_right expand_more expand_less business check close'.split())
for folder in [f,r]:
 (folder/'panel.json').write_text(json.dumps(dict(menu=menu,icons=icons,codes={n:int(maps[n+'_baseline'],16) for n in names}),ensure_ascii=False,indent=2),'utf8')
fonts=b/'react_native_app/android/app/src/main/assets/fonts';fonts.mkdir(exist_ok=True,parents=True)
shutil.copy(sdk/'materialicons-regular.otf',fonts/'ObraIcons.otf')
shutil.copy(sdk/'materialicons_license.txt',fonts/'license.txt')
for night,filename in [(False,'plano.png'),(True,'noche.png')]:
 scale=4
 im=Image.new('RGB',(400*scale,168*scale))
 t=ImageDraw.Draw(im,'RGBA')
 def xy(x,y):return (int((x+232)*scale),int((y+18)*scale))
 def line(x,y,u,v,c,w=1):t.line([xy(x,y),xy(u,v)],fill=c,width=int(w*scale))
 def rect(x,y,w,h,c):t.rectangle([xy(x,y),xy(x+w,y+h)],fill=c)
 colors=['141e34','1b3263','265092'] if night else ['102e70','1654c4','3487ed']
 for i in range(1600):
  z=i/800;j=int(z);a,b2=[bytes.fromhex(q) for q in colors[j:j+2]]
  t.line([(i,0),(i,672)],fill=tuple(int(x+(y-x)*(z-j)) for x,y in zip(a,b2)))
 c='#98caff' if night else '#c2edff';navy='#101d39' if night else '#0c388c'
 if night:
  t.ellipse([xy(62,42),xy(82,62)],fill='#e3f0ff')
  for i in range(25):rect(13+i*47%151,4+i*31%74,1,1,c)
 else:
  t.ellipse([xy(38,22),xy(192,176)],fill=(255,255,255,22))
  for i in range(11):
   line(10+i*16,0,10+i*16,150,(194,237,255,34),.6);line(0,i*16,168,i*16,(194,237,255,34),.6)
 for i in range(7):rect(i*27,90+i%3*11,23,60,(194,237,255,38))
 for x in [102,109]:line(x,30,x,144,c,1.7)
 for y in range(32,135,10):line(102,y,109,y+10,c);line(109,y,102,y+10,c)
 line(24,24,149,24,c);line(24,31,149,31,c,2)
 for x in range(24,138,12):line(x,31,x+6,24,c);line(x+6,24,x+12,31,c)
 for v in [(34,24,105,5),(105,5,146,24),(105,5,105,24),(42,31,42,54),(46,31,46,54),(44,57,31,65),(44,57,57,65)]:line(*v,c)
 for v in [(135,32,14,8),(92,32,10,10),(41,53,6,4),(26,65,36,4)]:rect(*v,c)
 rect(94,33,7,6,navy)
 for x,y,n in [(118,62,4),(50,84,4),(84,112,3),(16,123,3)]:
  w=n*9+4;rect(x,y,w,150-y,'#3461a0' if night else '#609eec');rect(x+w,y,13,150-y,navy)
  for j in range(y,149,13):
   rect(x-2,j,w+3,2,c);rect(x+w+1,j,13,2,'#578de0')
   for k in range(n):rect(x+3+k*9,j+4,6,8,('#ffd995' if (k*3+j+x)%7<2 else navy) if night else '#184fa8')
  for k in range(n+1):line(x+1+k*9,y-7,x+1+k*9,y,c)
 for folder in [r,f]:im.save(folder/filename)

