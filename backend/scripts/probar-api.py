import concurrent.futures, json, os, urllib.request, urllib.error, uuid

def uid(): return str(uuid.uuid4())
base = os.environ['OBRA_TEST_URL'].rstrip('/') + '/api'
password = os.environ['OBRA_TEST_PASSWORD']
client = urllib.request.build_opener()
headers = {'Accept': 'application/json'}

def request(method, path, body=None, expected=200):
    data = None if body is None else json.dumps(body).encode()
    req = urllib.request.Request(base + path, data=data, method=method,
        headers={**headers, 'Content-Type': 'application/json'})
    try:
        response = client.open(req, timeout=15)
    except urllib.error.HTTPError as error:
        response = error
    with response:
        raw = response.read()
        result = json.loads(raw) if raw else None
        if expected is not None: assert response.status == expected, (method,path,response.status,result)
        return response.status,result

request('GET', '/obras', expected=401)
_, session = request('POST', '/auth/login', {'usuario': 'jefatura', 'password': password})
assert session['tipo'] == 'Bearer' and session['usuario'] == 'jefatura'
headers['Authorization'] = 'Bearer ' + session['token']
_,obra=request('POST','/obras',{'nombre':'Obra QA '+uid()[:8],'direccion':'Santa Victoria, Chiclayo'},201)
ruta='/obras/'+str(obra['id'])
datos={'codigo':'cem-001','nombre':'Cemento Portland Tipo I','unidad':'bolsas','ubicacion':'Depósito A','costoUnitario':29.5,'stockMinimo':10,'stockObjetivo':50}
_,mat=request('POST',ruta+'/materiales',datos,201)
assert mat['stockActual']==0 and mat['codigo']=='CEM-001',mat
request('POST',ruta+'/materiales',datos,409)
request('GET',ruta+'/materiales/'+str(mat['id']))
m=ruta+'/movimientos'
def mov(tipo,cantidad,**campos):
    return dict(materialId=mat['id'],solicitudId=uid(),tipo=tipo,cantidad=cantidad,**campos)
request('POST',m,mov('INGRESO',50),201)
s=mov('SALIDA',12,partida='Asentado de muros',zona='Bloque A')
_,salida=request('POST',m,s,201)
assert salida['saldoPosterior']==38
_,replay=request('POST',m,s)
assert replay['id']==salida['id']
request('POST',m,{**s,'cantidad':3},409)
request('POST',m,mov('DEVOLUCION',13,salidaId=salida['id']),409)
_,devolucion=request('POST',m,mov('DEVOLUCION',2,salidaId=salida['id']),201)
assert devolucion['saldoPosterior']==40 and devolucion['zona']=='Bloque A'
request('POST',m,mov('CONTEO',37,saldoEsperado=38,observacion='Diferencia física'),409)
request('POST',m,mov('CONTEO',37,saldoEsperado=40),400)
request('POST',m,mov('CONTEO',37,saldoEsperado=40,observacion='Rotura en traslado'),201)
request('POST',m,mov('MERMA',1,observacion='Humedad'),201)
request('POST',m,mov('SALIDA',40,partida='Asentado de muros',zona='Bloque A'),409)
request('PUT',ruta+'/materiales/'+str(mat['id']),{**datos,'unidad':'kg'},409)
request('PUT',ruta+'/materiales/'+str(mat['id']),{**datos,'ubicacion':'Tarima 02'})
with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
    def retirar(_):
        return request('POST',m,mov('SALIDA',30,partida='Asentado de muros',zona='Bloque B'),None)[0]
    assert sorted(pool.map(retirar,range(2))) == [201,409]
_,kardex=request('GET',m+'?materialId='+str(mat['id']))
assert len(kardex)==6 and kardex[0]['saldoPosterior']==6,kardex
_,detalle=request('GET',m+'/'+str(salida['id']))
assert detalle['registradoPor']=='jefatura'
_,otra=request('POST','/obras',{'nombre':'Anexo QA','direccion':'Patio norte'},201)
request('GET','/obras/'+str(otra['id'])+'/materiales/'+str(mat['id']),expected=404)
request('POST','/obras/'+str(otra['id'])+'/movimientos',mov('INGRESO',8),404)
request('PUT',ruta,{'nombre':'Almacén verificado','direccion':'Chiclayo'})
assert request('GET',ruta)[1]['nombre']=='Almacén verificado'
del headers['Authorization']
request('POST', m, mov('INGRESO',1),401)
print('OK: inventario, idempotencia, concurrencia y autenticación JWT de jefatura.')
