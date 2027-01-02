// Sala de juegos. Pantallas y estados con datos de ejemplo; las reglas están en docs/juegos.md.
function createJuegos({btn,goBtn,icon,plainTop,footer,google,apple,crest,app,big,route,navigate,draw,announce,warn,reduce,pedido,sesion}){
const {INK,card,joker,back,matches}=createNaipes(crest);

const mini=`<svg viewBox="0 0 92 92" width="92" aria-hidden="true"><rect x="2" y="2" width="88" height="88" rx="8" fill="#fff"/><path d="M31 2h30v88H31zM2 31h88v30H2z" fill="#d9f4fd"/><path d="M31 31h30v30H31z" fill="#8fdcf5"/><path d="M31 2V90M61 2V90M2 31H90M2 61H90" stroke="${INK}" stroke-width="2.4"/><rect x="2" y="2" width="88" height="88" rx="8" fill="none" stroke="${INK}" stroke-width="2.6"/>${[[16,23,5],[46,53,1],[76,23,9],[16,83,3],[76,53,7],[46,83,8]].map(([x,y,n])=>`<text x="${x}" y="${y}" font-size="20" font-weight="800" text-anchor="middle" fill="${INK}" font-family="DM Sans">${n}</text>`).join('')}</svg>`;

// Las bochas de cada dibujo: color, centro y radio. La celeste es de quien usa la app.
const CELESTE='#1aa7dc',ROJA='#e4573d',BOCHIN='#ffc233';
const bochas=(w,h,lista)=>`<svg viewBox="0 0 ${w} ${h}" width="${w}" aria-hidden="true">${lista.map(([,x,y,r])=>`<ellipse cx="${x}" cy="${y+r}" rx="${r}" ry="${r*.18}" fill="${INK}" opacity=".14"/>`).join('')}${lista.map(([color,x,y,r])=>`<circle cx="${x}" cy="${y}" r="${r}" fill="${color}" stroke="${INK}" stroke-width="2.4"/><circle cx="${x}" cy="${y}" r="${r*.62}" fill="none" stroke="#fff" stroke-opacity=".8" stroke-width="${r*.13}" stroke-linecap="round" pathLength="360" stroke-dasharray="62 298" transform="rotate(190 ${x} ${y})"/>`).join('')}</svg>`;
const dosBochas=bochas(112,80,[[CELESTE,80,34,27],[ROJA,32,43,27],[BOCHIN,66,64,11]]);
const dosTantos=bochas(200,76,[[ROJA,130,20,16],[CELESTE,32,27,16],[BOCHIN,60,40,8],[ROJA,178,46,16],[CELESTE,86,54,16]]);

// Una carta es «7-espada», «C» (comodín) o «» (boca abajo).
const partes=c=>{const [n,palo]=c.split('-');return [Number(n),palo]};
const nombre=c=>c==='C'?'comodín':c.replace('-',' de ');
const dibujo=c=>!c?back():c==='C'?joker():card(...partes(c));
const naipe=(c,{giro=0,y=0,cls='',act='',attrs='',extra=''}={})=>{
 const cuerpo=`<span class="giro" style="--g:${giro}deg${y?`;--y:${y}px`:''}"><span class="cara">${dibujo(c)}</span>${extra}</span>`;
 return act?`<button type="button" class="naipe ${cls}" data-act="${act}" ${attrs}>${cuerpo}</button>`:`<span class="naipe ${cls}">${cuerpo}</span>`;
};
const abanico=(cartas,w,paso,apertura=11)=>`<div class="abanico" style="--w:${w}px;--p:${paso}px">${cartas.map((c,i)=>{const k=i-(cartas.length-1)/2;return naipe(c,{giro:k*apertura,y:Math.abs(k)*6})}).join('')}</div>`;
const banner=(cartas,cls='')=>`<div class="mesa banner ${cls}" aria-hidden="true">${abanico(cartas,cls==='alto'?108:84,cls==='alto'?(cartas.length>3?54:70):60,9)}</div>`;

const cabecera=(titulo,vuelta='juegos',menu='')=>plainTop(titulo,vuelta).replace('</header>',(menu?btn('go:'+menu,icon('more'),'mas','aria-label="Más opciones"'):'')+'</header>');
const franja=()=>{const p=pedido();return p?btn('go:seguimiento',`<i></i>${p.estado}<span>Pedido ${p.number}${p.hora?' · '+p.hora:''}</span>${icon('next')}`,'enCurso'):''};
const acciones=body=>footer(body).replace('<footer>','<footer class="acciones">');
const fila=(botones,cls='')=>`<div class="fila ${cls}">${botones.map(([texto,a,clase='soft',attrs=''])=>btn(a.includes(':')?a:'go:'+a,texto,clase,attrs)).join('')}</div>`;
const reloj=s=>`<div class="reloj ${s<=10?'poco':''}" style="--queda:${s/60*100}%">${s<=10?`<span>Te quedan ${s} segundos para jugar</span>`:'<span class="sr">Tenés 60 segundos por jugada</span>'}<i></i></div>`;
const hoja=(titulo,body)=>`<div class="hoja"><div role="dialog" aria-modal="true" aria-labelledby="hojaTitulo"><h2 id="hojaTitulo">${titulo}</h2>${body}</div></div>`;

let mesaActual='truco',guardada='',pendiente='mesas',ayudaVuelta='juegos',version=0;

/* ---------- Truco ---------- */
const NIVELES=['Fácil','Normal','Difícil','Experto'];
const FLOR=['7-espada','6-espada','3-espada'],SUYAS_FLOR=['12-copa','4-copa','5-copa'];
// `vale`: lo que vale el truco querido; `quiero`: quién puede subirlo; `envido`: ya no se puede cantar;
// `canto`: el que espera respuesta; `cuentas`: lo que se anotó en la mano, con 0 para quien usa la app y 1 para el rival.
const nuevaMano=({puntos=[12,9],hasta=30,mesa='truco',flor=false,nivel=2}={})=>({puntos:[...puntos],hasta,mesa,flor,nivel,
 mias:flor?[...FLOR]:['7-espada','6-espada','12-copa'],suyas:flor?[...SUYAS_FLOR]:['1-basto','4-copa','3-oro'],
 bazas:[],ocupado:false,vale:1,quiero:'',envido:false,canto:'',pide:2,cuentas:[],tanto:null,fin:null});
let T=nuevaMano();
const fuerza=c=>{
 const bravas=['7-oro','7-espada','1-basto','1-espada'].indexOf(c);
 return bravas>=0?20+bravas:[4,5,6,7,10,11,12,1,2,3].indexOf(partes(c)[0]);
};
// 1 gana quien usa la app, -1 el rival, 0 parda.
const quienBaza=([suya,mia])=>Math.sign(fuerza(mia)-fuerza(suya));
function quienMano(bazas){
 const [a,b,c]=bazas.map(quienBaza);
 if(b===undefined)return null;
 if(a===0)return b||(c===undefined?null:c||1);
 if(b===0||b===a)return a;
 return c===undefined?null:c||a;
}
const conRuben=()=>T.mesa==='truco-persona',rival=()=>conRuben()?'Rubén':'La máquina',corto=()=>conRuben()?'Rubén':'Máquina',enFrase=()=>conRuben()?'Rubén':'la máquina';
const ESCALA=['','','Truco','Retruco','Vale cuatro'],pedir=v=>v===2?'Truco':'Quiero '+ESCALA[v].toLowerCase();
const TANTO='<p>Tenés <b>33</b> de envido</p>',FLOR36='Tenés <b>flor de 36</b>.';
const Q=['Quiero','contestar:si','primary'],NO=['No quiero','contestar:no','outline'],SUBIR=v=>[pedir(v),'cantar:truco'],SEGUIR=[[['Seguir la mano','seguir:','primary']]];
const ENVIDOS=[['Envido','cantar:envido'],['Real envido','cantar:real'],['Falta envido','cantar:falta']];
const PERSONA={mesa:'truco-persona'},CORRIDA={bazas:[['4-copa','6-espada']],mias:['7-espada','12-copa'],suyas:['1-basto','3-oro'],envido:true};
// Lo que canta el rival: a cuánto lleva el truco, o cuánto suma el envido si se quiere.
const PIDE={'truco-canto':2,'truco-tiempo':2,'truco-retruco':3,'truco-vale-cuatro':4},SUMA={'truco-envido':2,'truco-real-envido':3};
// Cada estado dice qué se canta, qué se lee y qué se puede tocar. `libre`: se juega tocando las cartas. `ej`: el ejemplo del selector.
const TRUCO={
 truco:{libre:true},
 'truco-pedido':{libre:true,ej:{mesa:'truco-pedido'}},
 'truco-persona':{libre:true,ej:PERSONA,tiempo:48},
 'truco-envido':{canto:'¡Envido!',texto:TANTO,filas:()=>[[Q,NO],ENVIDOS]},
 'truco-real-envido':{canto:'¡Real envido!',texto:TANTO,filas:()=>[[Q,NO],[ENVIDOS[2]]]},
 'truco-falta-envido':{canto:'¡Falta envido!',texto:TANTO,filas:()=>[[Q,NO]]},
 'truco-tantos':{ej:{puntos:[14,9],envido:true,cuentas:[['Envido, 33 a 4',0,2]],tanto:['Son buenas','Ganaste el envido','Tenés 33 y la máquina 4. Sumás 2.']},filas:()=>SEGUIR},
 'truco-canto':{canto:'¡Truco!',filas:()=>[[Q,SUBIR(3),NO],...T.envido?[]:[ENVIDOS]]},
 'truco-mi-canto':{filas:()=>[]},
 'truco-retruco':{canto:'¡Quiero retruco!',ej:{...CORRIDA,vale:2},texto:'<p>Si querés, la mano vale 3.</p>',filas:()=>[[Q,NO],[SUBIR(4)]]},
 'truco-vale-cuatro':{canto:'¡Quiero vale cuatro!',ej:{...CORRIDA,vale:3},texto:'<p>Si querés, la mano vale 4.</p>',filas:()=>[[Q,NO]]},
 'truco-mi-flor':{libre:true,ej:{flor:true}},
 'truco-flor':{canto:'¡Flor!',ej:{flor:true},texto:'<p>Vos también tenés <b>flor, de 36</b>.</p>',filas:()=>[[['Con flor me achico','contestar:no','outline']],[['Contraflor','cantar:contraflor','primary'],['Contraflor al resto','cantar:resto']]]},
 'truco-flor-rival':{canto:'¡Flor!',ej:{suyas:SUYAS_FLOR,puntos:[12,12],envido:true,cuentas:[['Flor',1,3]]},texto:'<h2>La máquina suma 3</h2><p>No tenés flor. En esta mano no hay envido.</p>',filas:()=>SEGUIR},
 'truco-achico':{canto:'Con flor me achico',ej:{flor:true,puntos:[16,9],envido:true,cuentas:[['Flor achicada',0,4]]},texto:'<h2>Sumás 4</h2><p>La máquina no quiso comparar las flores.</p>',filas:()=>SEGUIR},
 'truco-contraflor':{canto:'¡Contraflor!',ej:{flor:true},texto:`<p>${FLOR36} Si querés, vale 6. Si no, el rival suma 4.</p>`,filas:()=>[[Q,NO]]},
 'truco-contraflor-resto':{canto:'¡Contraflor al resto!',ej:{flor:true},texto:`<p>${FLOR36} Si querés, la mejor flor gana el partido. Si no, el rival suma 4.</p>`,filas:()=>[[Q,NO]]},
 'truco-tiempo':{ej:PERSONA,tiempo:10,canto:'¡Truco!',texto:'',filas:()=>[[Q,NO],[SUBIR(3)]]},
 'truco-maquina':{ej:{...PERSONA,...CORRIDA},texto:'<h2>La máquina jugó por vos</h2><p>Se terminó tu tiempo. Si pasa dos veces más seguidas, perdés el partido.</p>',filas:()=>[[['Seguir jugando','truco-persona','primary']]]},
 'truco-maquina-rival':{ej:{...PERSONA,...CORRIDA},texto:'<h2>La máquina jugó por Rubén</h2><p>Se terminó su tiempo. Ahora te toca a vos.</p>',filas:()=>[[['Seguir jugando','truco-persona','primary']]]},
 'truco-sin-conexion':{ej:{...PERSONA,...CORRIDA},texto:'<h2>Sin conexión</h2><p>La partida sigue en la mesa. Si se termina tu tiempo, la máquina juega por vos.</p>',filas:()=>[[['Reintentar','truco-reconectando','primary']]]},
 'truco-reconectando':{ej:{...PERSONA,...CORRIDA},texto:'<h2 role="status">Volviendo a la mesa…</h2><p>Enseguida te mostramos cómo sigue la partida.</p>',filas:()=>[]}
};
// Ejemplos de las pantallas que no son la mesa.
const EJEMPLOS={
 'truco-fin-mano':{mias:[],suyas:[],bazas:[['1-basto','6-espada'],['4-copa','12-copa'],['3-oro','7-espada']],puntos:[16,9],fin:0,cuentas:[['Envido, 33 a 4',0,2],['Truco querido',0,2]]},
 'truco-ganado':{puntos:[30,22]},'truco-perdido':{puntos:[26,30]},'juego-retirarse':PERSONA
};
const ejemplo=id=>{const ej=structuredClone(TRUCO[id]?.ej||EJEMPLOS[id]||{});return {...nuevaMano(ej),canto:TRUCO[id]?.canto||id==='truco-mi-canto'?id:'',...ej}};
// Quien tiene el quiero puede subir el truco; el envido se canta antes de jugar la primera carta.
function turnoLibre(){
 const toca=!T.ocupado,primera=!T.bazas.some(b=>b[1]),tantos=primera&&!T.envido,sube=T.vale<4&&T.quiero!=='rival';
 const aviso=T.vale>1?`${ESCALA[T.vale]} querido: la mano vale ${T.vale}.`:tantos?(T.flor?FLOR36:'Tenés <b>33</b> de envido.'):'Tocá una carta para jugarla.';
 const truco=[...sube?[[...SUBIR(T.vale+1),tantos&&T.flor?'soft':'primary']]:[],['Irme al mazo','mazo:','outline']];
 const filas=!tantos?[truco]:T.flor?[[['¡Flor!','cantar:flor','primary']],truco]:[truco,ENVIDOS];
 return [`<p role="status">${toca?'Te toca. '+aviso:'Le toca a '+enFrase()}</p>`,filas.map(f=>f.map(([t,a,c])=>[t,a,c,toca?'':'disabled']))];
}
function textoCanto(id,e){
 if(id==='truco-tantos')return `<h2>${T.tanto[1]}</h2><p>${T.tanto[2]}</p>`;
 if(id==='truco-mi-canto')return `<p role="status">Esperando que conteste ${enFrase()}…</p>`;
 if(id==='truco-canto')return T.envido?'<p>Si querés, la mano vale 2.</p>':'<p>Tenés <b>33</b>. El envido está primero.</p>';
 return e.texto;
}
function tanteo(){
 const [yo,otro]=T.puntos;
 if(big())return `<div class="marcador"><div>Vos<br>${yo}</div><div>${corto()}<br>${otro}</div></div>`;
 const k=Math.max(yo,otro)>15?20:24,linea=(quien,n)=>`<div>${quien} ${n}</div><div class="fosforos">${matches(n,k)}</div>`;
 return `<div class="papel-tanteo">${linea('Vos',yo)}${linea(corto(),otro)}</div>`;
}
const mazoTruco=dorsos=>`<div class="dorsos" aria-hidden="true">${Array.from({length:dorsos},(_,i)=>naipe('',{giro:(i-(dorsos-1)/2)*8})).join('')}</div>`;
const bazasDe=bazas=>`<div class="bazas" role="group" aria-label="Cartas jugadas">${bazas.map(([suya,mia])=>`<div class="baza">${suya?naipe(suya,{giro:-4,cls:'suya'}):''}${mia?naipe(mia,{giro:4,cls:'mia'}):''}</div>`).join('')}</div>`;
function truco(id){
 const e=TRUCO[id],n=T.mias.length,[texto,filas]=e.libre?turnoLibre():[textoCanto(id,e),e.filas()],canto=id==='truco-tantos'?T.tanto[0]:e.canto;
 return cabecera('Truco a '+T.hasta,'juegos','juego-menu')+franja()+`<main class="mesa truco">${big()?'':mazoTruco(T.suyas.length)}
 ${tanteo()}<div class="rival">${big()?'':`<div class="rotulo">${rival()}${conRuben()?'':`<small>${NIVELES[T.nivel]}</small>`}</div>`}${canto?`<div class="globo" role="status">${canto}</div>`:''}</div>
 ${bazasDe(T.bazas)}${id==='truco-mi-canto'?`<div class="canto-mio"><div class="globo mio">¡${pedir(T.pide)}!</div></div>`:''}
 <div class="mano" role="group" aria-label="Tus cartas">${T.mias.map((c,i)=>naipe(c,{giro:(i-(n-1)/2)*6,y:Math.abs(i-(n-1)/2)*5,act:'jugar:'+i,attrs:`aria-label="${nombre(c)}" ${e.libre?'':'aria-disabled="true"'}`})).join('')}</div>
 </main>`+acciones(`${e.tiempo?reloj(e.tiempo):''}<div>${texto}</div>${filas.map(f=>fila(f,f.length>2?'chica':'')).join('')}`);
}
function trucoFinMano(){
 const col=(lado,resto)=>[...T.bazas.filter(b=>b[lado]).map(b=>{const w=b[0]&&b[1]&&quienBaza(b)===(lado?1:-1);return naipe(b[lado],{cls:w?'gano':'',extra:w?`<span class="marca" role="img" aria-label="ganó">${icon('check')}</span>`:''})}),...resto.map(c=>naipe(c))].join('');
 return cabecera('Fin de la mano','juegos','juego-menu')+franja()+`<main class="mesa"><div class="vista"><b class="rotulo">${rival()}</b><div>${col(0,T.suyas)}</div><div>${col(1,T.mias)}</div><b class="rotulo">Vos</b></div></main>`
 +acciones(`<h2>${T.fin===0?'Ganaste la mano':'Ganó '+enFrase()}</h2><div class="cuentas">${T.cuentas.map(([t,quien,n])=>`<div class="between"><span>${t}</span><b>${quien?corto():'Vos'} +${n}</b></div>`).join('')}</div><p><b>Vos ${T.puntos[0]} · ${corto()} ${T.puntos[1]}</b></p>${btn('otraMano','Siguiente mano','primary')}`);
}

// Los cantos. Cuánto vale cada respuesta sale de docs/juegos.md.
function anotar(quien,n,cuenta){
 T.puntos[quien]=Math.min(T.hasta,T.puntos[quien]+n);T.cuentas.push([cuenta,quien,n]);
 if(T.puntos[quien]<T.hasta)return false;
 navigate(quien?'truco-perdido':'truco-ganado');return true;
}
function terminar(quien,cuenta,n){T.fin=quien;T.canto='';if(!anotar(quien,n,cuenta))navigate('truco-fin-mano')}
// Se resuelve el envido o la flor. Si había un truco sin contestar, después se contesta.
function tantos(quien,n,cuenta,tanto){
 T.envido=true;T.tanto=tanto;if(!PIDE[T.canto])T.canto='';
 if(anotar(quien,n,cuenta))return;
 navigate(tanto?'truco-tantos':T.canto||T.mesa);if(quien)announce(`${rival()} suma ${n}`);
}
const gano=(que,mio,suyo,n)=>tantos(0,n,`${que[0].toUpperCase()+que.slice(1)}, ${mio} a ${suyo}`,['Son buenas',`Ganaste ${que==='envido'?'el':'la'} ${que}`,`Tenés ${mio} y ${enFrase()} ${suyo}. Sumás ${n}.`]);
const noQuiso=(que,n)=>tantos(0,n,que+' no querida',['No quiero',`${rival()} no quiso`,`Sumás ${n}.`]);
const querido=(vale,quiero)=>{Object.assign(T,{vale,quiero,envido:true,canto:''});navigate(T.mesa)};
function cantar(tipo){
 const id=route(),antes=SUMA[id]||0;
 if(TRUCO[id]?.libre?T.ocupado:T.canto!==id)return navigate(T.mesa);
 if(tipo==='truco'){if(PIDE[id])T.vale=PIDE[id];T.pide=T.vale+1;T.canto='truco-mi-canto';return navigate(T.canto)}
 if(tipo==='flor'){T.canto='truco-contraflor';return navigate(T.canto)}
 if(tipo==='contraflor')return gano('contraflor',36,29,6);
 if(tipo==='resto')return noQuiso('Contraflor al resto',4);
 if(tipo==='falta')return noQuiso('Falta envido',Math.max(1,antes));
 gano('envido',33,4,antes+(tipo==='real'?3:2));
}
function contestar(si){
 const id=route(),flor=id.includes('flor'),[yo,otro]=T.puntos,mayor=Math.max(yo,otro);
 if(T.canto!==id)return navigate(T.mesa);
 if(PIDE[id])return si?querido(PIDE[id],'yo'):terminar(1,ESCALA[PIDE[id]]+' no querido',T.vale);
 if(!si)return tantos(1,flor?4:1,id==='truco-flor'?'Flor achicada':flor?'Contraflor no querida':'Envido no querido');
 if(flor)return gano('contraflor',36,29,id==='truco-contraflor'?6:T.hasta-yo);
 gano('envido',33,4,SUMA[id]||T.hasta-(mayor*2>T.hasta?mayor:yo));
}
// Lo que contesta el rival a un truco propio, desde los botones de simular.
function contestaRival(que){
 if(T.canto!=='truco-mi-canto')return navigate(T.mesa);
 if(que==='quiere')return querido(T.pide,'rival');
 if(que==='no')return terminar(0,ESCALA[T.pide]+' no querido',T.vale);
 Object.assign(T,{vale:T.pide,envido:true,canto:T.pide===2?'truco-retruco':'truco-vale-cuatro'});navigate(T.canto);
}
const irseAlMazo=()=>terminar(1,'Te fuiste al mazo',T.vale===1&&!T.cuentas.length&&!T.bazas.some(b=>b[1])?2:T.vale);
const FINALES={
 'truco-ganado':['Truco','¡Ganaste!',()=>`Le ganaste a ${enFrase()} ${T.puntos.join(' a ')}.`,['1-espada','1-basto','7-espada'],1],
 'truco-perdido':['Truco',()=>'Ganó '+enFrase(),()=>`Terminaron ${T.puntos[1]} a ${T.puntos[0]}. Otra vez será.`,['4-copa','5-basto','4-oro'],1],
 'truco-rival-retirado':['Truco','¡Ganaste!','Rubén se retiró de la mesa.',['1-espada','1-basto','7-espada']],
 'truco-perdido-tiempo':['Truco','Ganó Rubén','Se terminó tu tiempo tres veces seguidas.',['4-copa','5-basto','4-oro']],
 'truco-retirado':['Truco','Te retiraste','Ganó Rubén.',['4-copa','5-basto','4-oro']],
 'chinchon-ganado':['Chinchón','¡Ganaste!','Los demás pasaron los 100.',['4-oro','5-oro','6-oro','7-oro'],1,[['Vos',64],['Tito',103],['Marta',108],['Rubén',117]]],
 'chinchon-perdido':['Chinchón','Quedaste afuera','Te pasaste de 100. Ganó Tito.',['12-copa','11-basto','10-oro'],1,[['Tito',58],['Marta',101],['Vos',106],['Rubén',112]]]
};
function final(id){
 const [juego,titulo,texto,cartas,otra,tabla]=FINALES[id].map(x=>typeof x==='function'?x():x);
 return cabecera(juego)+franja()+`<main>${banner(cartas,'alto')}<div class="content stack"><div class="intro"><h1>${titulo}</h1><p>${texto}</p></div>${tabla?`<div class="cuentas">${tabla.map(([n,p])=>`<div class="between"><span>${n==='Vos'?'<b>Vos</b>':n}</span><b>${p} puntos</b></div>`).join('')}</div>`:''}</div></main>`
 +acciones(`${otra?goBtn(juego==='Truco'?'armar-truco':'armar-chinchon','Jugar otra','primary'):''}${goBtn('juegos','Volver a la sala',otra?'link':'primary')}`);
}

/* ---------- Chinchón ---------- */
const POSIBLES=[['4-oro','5-oro','6-oro'],['11-copa','11-espada','11-basto']];
// El mazo no repite cartas de la mano, del pozo ni de las que muestran los demás, y no arma juegos que no estén en POSIBLES.
const nuevoChinchon=()=>({mano:[...POSIBLES.flat(),'2-copa'],pozo:['9-basto','3-espada'],mazo:['12-basto','8-copa','1-espada','7-basto','10-copa','5-espada','2-oro','12-espada','4-copa','7-espada','8-oro'],robada:'',delPozo:false,sel:''});
let C=nuevoChinchon(),corte=null;
// Si el mazo se termina, sigue el pozo menos la última.
const delMazo=()=>{if(!C.mazo.length)C.mazo=C.pozo.splice(0,C.pozo.length-1);return C.mazo.shift()};
const juegosDe=mano=>POSIBLES.filter(g=>g.every(c=>mano.includes(c)));
const sueltasDe=mano=>mano.filter(c=>!juegosDe(mano).flat().includes(c));
const puntosDe=cartas=>cartas.reduce((s,c)=>s+partes(c)[0],0);
const lista=cartas=>cartas.map(nombre).join(', ').replace(/, ([^,]*)$/,' y $1');
const dosFilas=()=>big()||app.clientWidth<380;
const silla=(donde,n,p,toca)=>`<div class="silla rotulo ${donde} ${toca?'toca':''}">${n}<small>${p} puntos</small></div>`;
const lomo=(donde,cantidad,giro)=>`<div class="lomo ${donde}" aria-hidden="true">${Array.from({length:cantidad},(_,i)=>naipe('',{giro:giro+(i-(cantidad-1)/2)*(giro>0?5:-5)})).join('')}</div>`;
function chinchon(id){
 const robar=id==='chinchon-robar',espera=id==='chinchon',mano=C.robada?[...C.mano,C.robada]:C.mano;
 const grupos=juegosDe(C.mano),queda=mano.filter(c=>c!==C.sel),sueltas=sueltasDe(queda),puntos=puntosDe(sueltas),puede=!!C.sel&&juegosDe(queda).length>0&&puntos<=5;
 const texto=espera?(puntosDe(sueltasDe(C.mano))<=5?`Te queda suelto el ${lista(sueltasDe(C.mano))}, podés cortar en tu turno`:'Mirá tus cartas mientras juegan los demás')
  :robar?`Robá del mazo o llevate el ${nombre(C.pozo.at(-1))}`
  :!C.sel?(C.delPozo?`Tirá una carta. El ${nombre(C.robada)} recién salió del pozo: te lo quedás en este turno.`:`Robaste el ${nombre(C.robada)}. Tocá la carta que querés tirar.`)
  :puede?(sueltas.length?`Podés cortar con ${puntos} ${puntos===1?'punto':'puntos'}: queda suelto el ${lista(sueltas)}`:'Podés cortar con todo ligado: restás 10'):`Vas a tirar el ${nombre(C.sel)}`;
 const turno=espera?'Le toca a Marta':robar?'Te toca robar':'Te toca tirar';
 const carta=c=>{
  const g=grupos.find(g=>g.includes(c)),cls=[g?'junta':'',g?.[0]===c?'primera':'',g?.at(-1)===c?'ultima':'',c===C.robada?'robada':'',c===C.sel?'elegida':''].join(' ');
  return naipe(c,{cls,act:'tocar:'+c,giro:dosFilas()||c===C.robada?0:(C.mano.indexOf(c)-3)*1.6,attrs:`aria-label="${nombre(c)}${g?', en un juego':''}${c===C.robada?', recién robada':''}" aria-pressed="${c===C.sel}" ${C.delPozo&&c===C.robada?'disabled':''}`});
 };
 const mazo=robar?naipe('',{act:'robar:mazo',attrs:'aria-label="Robar del mazo"'}):naipe('');
 const tapa=C.pozo.at(-1),pozo=tapa?(robar?naipe(tapa,{act:'robar:pozo',giro:-3,attrs:`aria-label="Llevarte el ${nombre(tapa)}"`}):naipe(tapa,{giro:-3,cls:'tapa-pozo'})):'';
 const botones=robar?[['Del mazo','robar:mazo','primary'],['Del pozo','robar:pozo']]
  :espera?[['Cortar','cortar','primary','disabled'],['Ordenar','ordenar:']]
  :[['Cortar','cortar:',puede?'primary':'outline',puede?'':'disabled'],['Tirar','tirar:',puede?'outline':'primary',C.sel?'':'disabled']];
 return cabecera('Chinchón a 100','juegos','juego-menu')+franja()+`<main class="mesa chinchon ${dosFilas()?'dos':''}">
 ${big()?`<div class="marcador">${[['Marta',61,espera],['Rubén',38],['Tito',12]].map(([n,p,t])=>`<div class="${t?'toca':''}">${n}<br>${p}<span class="sr"> puntos</span></div>`).join('')}</div>`
 :lomo('arriba',7,0)+lomo('izq',4,90)+lomo('der',4,-90)+silla('arriba','Rubén',38)+silla('izq','Marta',61,espera)+silla('der','Tito',12)}
 <div class="montones"><div class="monton">${mazo}</div><div class="monton">${C.pozo.length>1?naipe(C.pozo.at(-2),{giro:5}):''}${pozo}</div></div>
 ${big()?'':`<div class="turno"><span class="cartel">${turno}</span></div>`}
 <div class="siete" role="group" aria-label="Tus cartas">${mano.map(carta).join('')}</div>
 </main>`+acciones(`<p role="status">${big()?`<b>${turno}.</b> `:''}${texto}</p>${fila(botones)}`);
}
function chinchonFinMano(){
 const mano=corte||nuevoChinchon().mano,sueltas=sueltasDe(mano),puntos=puntosDe(sueltas),sigue=juegosDe(mano)[0]?.includes('4-oro');
 const jugadores=[
  ['Vos',24,sueltas.length?puntos:-10,'Cortaste',juegosDe(mano).map(g=>g[0]==='4-oro'?[...g,'7-oro*']:g),sueltas],
  ['Tito',12,31,'',[['3-oro','3-copa','3-basto']],['6-espada','6-basto','9-oro','10-oro']],
  ['Rubén',38,30,'',[['5-copa','6-copa','7-copa']],['12-oro','12-copa','4-basto','2-basto']],
  sigue?['Marta',61,0,'Acomodó el 7 de oro en tu escalera',[['8-espada','9-espada','10-espada'],['1-oro','1-copa','1-basto']],[]]
   :['Marta',61,7,'',[['8-espada','9-espada','10-espada'],['1-oro','1-copa','1-basto']],['7-oro']]
 ];
 const [w,p]=big()?[84,48]:app.clientWidth<366?[52,20]:[58,30];
 const grupo=(g,suelta)=>`<div class="abanico" style="--w:${w}px;--p:${p}px">${g.map(c=>naipe(c.replace('*',''),{cls:suelta?'suelta':c.endsWith('*')?'ajena':''})).join('')}</div>`;
 return cabecera('Fin de la mano','juegos','juego-menu')+franja()+`<main class="mesa lista">${jugadores.map(([n,antes,suma,nota,grupos,sueltas])=>`<section class="bajada"><div class="between"><b>${n}</b><span>${antes} ${suma<0?'−':'+'} ${Math.abs(suma)} = <b>${antes+suma}</b></span></div><p>${nota?nota+'. ':''}${sueltas.length?(sueltas.length===1?'Suelta: ':'Sueltas: ')+lista(sueltas):'Sin cartas sueltas'}</p><div class="grupos">${grupos.map(g=>grupo(g)).join('')}${sueltas.length?grupo(sueltas,true):''}</div></section>`).join('')}</main>`
 +acciones(`<p><b>${sueltas.length?`Cortaste con ${puntos}`:'Cortaste con todo ligado'}.</b> Nadie pasó los 100, sigue el partido.</p>${btn('otraMano','Siguiente mano','primary')}`);
}

/* ---------- Sudoku ---------- */
const SOLUCION='534678912672195348198342567859761423426853791713924856961537284287419635345286179',FIJOS='530070000600195000098000060800060003400803001700020006060000280000419005000080079';
const nuevoSudoku=(nivel=2)=>({nivel,n:[...FIJOS].map((d,i)=>Number(d)||{2:4,3:6,10:7,21:3,29:9}[i]||0),notas:{42:[2,7,9]},sel:4,lapiz:false,pasos:[],pista:null});
let S=nuevoSudoku();
const vecinas=(a,b)=>a!==b&&((a/9|0)===(b/9|0)||a%9===b%9||((a/27|0)===(b/27|0)&&(a%9/3|0)===(b%9/3|0)));
const repetida=i=>!!S.n[i]&&S.n.some((v,j)=>v===S.n[i]&&vecinas(i,j));
const casas=['cuadro','fila','columna'].flatMap(tipo=>[...Array(9).keys()].map(k=>({tipo,area:[...Array(81).keys()].filter(i=>k===(tipo==='fila'?i/9|0:tipo==='columna'?i%9:(i/27|0)*3+(i%9/3|0)))})));
const entra=(i,d)=>!S.n[i]&&!S.n.some((v,j)=>v===d&&vecinas(i,j));
const completos=()=>[1,2,3,4,5,6,7,8,9].filter(d=>S.n.filter((v,i)=>v===d&&!repetida(i)).length===9);
// Alcanza para el tablero de ejemplo. La app sigue con las técnicas de los demás niveles y las explica igual.
function buscarPista(){
 const mal=S.n.findIndex((v,i)=>v&&v!==Number(SOLUCION[i]));
 if(mal>=0)return {i:mal,area:[],titulo:`El ${S.n[mal]} no va acá:`,texto:'borralo o cambialo.'};
 for(const {tipo,area} of casas)for(let d=1;d<=9;d++){
  const lugares=area.filter(i=>entra(i,d));
  if(lugares.length===1)return {i:lugares[0],d,area,titulo:`El ${d} iba acá:`,texto:`único lugar en ${tipo==='cuadro'?'el cuadro':'la '+tipo}.`};
 }
}
const tablero=fijo=>`<div class="tablero" role="group" aria-label="Tablero">${S.n.map((v,i)=>{
 const f=i/9|0,c=i%9,mal=repetida(i),notas=S.notas[i]||[];
 return btn('casilla:'+i,v||(notas.length?`<span class="notas">${[1,2,3,4,5,6,7,8,9].map(k=>`<i style="font-style:normal">${notas.includes(k)?k:''}</i>`).join('')}</span>`:''),`celda f${f} c${c} ${FIJOS[i]!=='0'?'fija':''} ${fijo?'':S.pista?i===S.pista.i?'pista':S.pista.area.includes(i)?'par':'':i===S.sel?'sel':v&&v===S.n[S.sel]?'igual':vecinas(i,S.sel)?'par':''} ${mal?'mal':''}`,`aria-label="Fila ${f+1}, columna ${c+1}, ${v?v+(mal?', repetido':''):notas.length?'notas '+notas.join(', '):'vacía'}" ${pulsada(!fijo&&i===S.sel)} ${fijo?'disabled':''}`);
}).join('')}</div>`;
const pulsada=si=>`aria-pressed="${si}"`;
const dato=(titulo,valor)=>`<span class="dato">${titulo}<b>${valor}</b></span>`;
// Lo propio va solo si la partida suma. Si no, el mismo lugar dice por qué.
const datos=()=>`<div class="datos">${dato(NIVELES[S.nivel],'08:42')}${route()==='sudoku-sin-sumar'?'<span class="razon">Sin ingresar, no suma para las tablas.</span>':dato('Tu mejor tiempo','07:15')+dato('Puntos del mes','185')}</div>`;
function sudoku(){
 const completo=S.n.every(Boolean),notas=S.notas[S.sel]||[],hechos=completos();
 return cabecera('Sudoku','juegos','sudoku-menu')+franja()+`<main class="pad sudoku">${datos()}${tablero()}
 ${S.pista?`<p class="explica" role="status"><b>${S.pista.titulo}</b> ${S.pista.texto}<small>Con pistas, ya no suma para las tablas.</small></p>`:completo?'<p class="note" role="alert" style="margin-top:12px">Llenaste el tablero, pero hay números repetidos. Están marcados en rojo y subrayados.</p>':big()&&notas.length?`<p>Notas: ${notas.join(', ')}</p>`:''}
 <div class="fila tres">${btn('deshacer',icon('undo')+'Deshacer','soft',S.pasos.length?'':'disabled')}${btn('borrar',icon('era')+'Borrar','soft')}${btn('lapiz',icon('edit')+'Notas',S.lapiz?'primary':'soft',pulsada(S.lapiz))}</div>
 <div class="teclado">${[1,2,3,4,5,6,7,8,9].map(n=>btn('numero:'+n,n,'tecla',hechos.includes(n)?`disabled aria-label="${n}, completo"`:'')).join('')}${btn('pista','Pista','link')}</div></main>`;
}
function sudokuResuelto(){
 return cabecera('Sudoku')+franja()+`<main class="pad sudoku">${tablero(true)}<div class="intro" style="margin-top:20px"><h1>¡Lo resolviste!</h1><p>${NIVELES[S.nivel]}, en 06:52</p><p class="suma" role="status">${route()==='sudoku-resuelto-espera'?'Sin conexión: tus puntos se suman solos cuando vuelva.':route()==='sudoku-resuelto-pista'?'Con pistas, no suma para las tablas.':'<b>Sumaste 50 puntos. Llevás 235 este mes.<br>¡Es tu mejor tiempo en Difícil!</b>'}</p></div></main>`+acciones(goBtn('armar-sudoku','Jugar otro','primary')+`<div class="fila dos">${goBtn('mejores-tiempos','Los mejores')}${goBtn('juegos','Volver a la sala')}</div>`);
}
function cambiar(fn){
 S.pasos.push(JSON.stringify([S.n,S.notas]));S.pista=null;fn();
 if(S.n.join('')===SOLUCION){S.sel=-1;return navigate('sudoku-resuelto')}
 draw(true);
}

/* ---------- Los mejores del sudoku ---------- */
const TIEMPOS=[['Elsa P.','05:48'],['Marta S.','06:02'],['Beto F.','06:31'],['Rubén A.','06:40'],['Ana Godoy','06:58'],['Vos','07:15'],['Tito M.','07:49'],['Nilda B.','08:20'],['Coco R.','09:05'],['Ana Giménez','09:37']];
const PUNTOS=[['Marta S.',640],['Rubén A.',575],['Tito M.',510],['Elsa P.',420],['Coco R.',385],['Nilda B.',310],['Beto F.',245],['Vos',185],['Ana Giménez',160],['Ana Godoy',120]];
const NOVIEMBRE=[['Elsa P.',710],['Marta S.',655],['Vos',430],['Rubén A.',390],['Beto F.',210]];
const B={nivel:2};
const COPAS=[['#ffcf4d',56,46],['#d5dfe4',44,18],['#e09a5f',40,10]];
const copa=(c,w)=>`<svg viewBox="0 0 60 62" width="${w}" aria-hidden="true" fill="none" stroke="#192f3b" stroke-width="3" stroke-linejoin="round"><path d="M14 12H4c0 14 5 18 13 19M46 12h10c0 14-5 18-13 19" stroke-width="3.4" stroke-linecap="round"/><path d="M13 5h34c1 20-4 33-17 34C17 38 12 25 13 5Z" fill="${c}"/><path d="M20 11c0 9 1 15 4 19" stroke="#fff" stroke-width="3.4" stroke-linecap="round" opacity=".8"/><path d="M27 39h6v9h-6z" fill="${c}"/><path d="M17 48h26v9H17z" fill="#7a4b22"/></svg>`;
function mejores(id){
 const mes=id==='mejores-otro-mes',puntos=mes||id==='mejores-puntos'||id==='mejores-meses',fuera=id==='mejores-lejos';
 const mensaje={'mejores-sin-nadie':'<p>Todavía no hay tiempos en este nivel. Resolvé uno sin pistas y quedás primero.</p>',
  'mejores-sin-conexion':'<p role="alert">No pudimos traer la tabla. Revisá la conexión.</p>'+goBtn('mejores-tiempos','Reintentar','soft'),
  'mejores-sin-sesion':'<p>Para ver las tablas y sumar, ingresá con tu cuenta. También podés jugar sin ingresar.</p>'+btn('conCuenta:mejores-tiempos','Ingresar','primary')}[id];
 let gente=(mensaje?[]:mes?NOVIEMBRE:puntos?PUNTOS:id==='mejores-pocos'?[['Vos','07:15']]:TIEMPOS).map(([n,v],i)=>({n:fuera&&n==='Vos'?'Lucía T.':n,v,i:i+1}));
 if(fuera)gente.push({n:'Vos',v:'12:36',i:14});
 const vos=g=>g?.n==='Vos'?'vos':'',podio=big()?0:3;
 const escalon=k=>{const g=gente[k],[c,w,alto]=COPAS[k];return `<li class="${vos(g)}" style="--alto:${alto}px;order:${[2,1,3][k]}"><span class="copa" style="height:${w*62/60}px">${g?copa(c,w):''}</span><div><i>${k+1}</i><b>${g?.n||''}</b><span>${g?.v??''}</span></div></li>`};
 return cabecera('Los mejores','armar-sudoku')+franja()+`<main><div class="pad filtros"><div class="segment parejo ${puntos?'right':''}">${btn('go:mejores-tiempos','Tiempos','',pulsada(!puntos))}${btn('go:mejores-puntos','Puntos del mes','',pulsada(puntos))}</div>${puntos?mes?'<h2>Noviembre de 2026</h2>':'':`<div class="tabs">${NIVELES.map((n,i)=>btn('mejorNivel:'+i,n,'',pulsada(B.nivel===i))).join('')}</div>`}</div>
 ${podio?`<ol class="podio">${[0,1,2].map(escalon).join('')}</ol>`:`<div class="podio solo">${copa(COPAS[0][0],64)}</div>`}
 ${mensaje?`<div class="mensaje">${mensaje}</div>`:`<ol class="puestos">${gente.slice(podio).map(g=>`<li class="${vos(g)}"><i>${g.i}</i><span>${g.n}</span><b>${g.v}</b></li>`).join('')}</ol>`}</main>`
 +(puntos?acciones(btn('go:mejores-meses','Campeones de otros meses'+icon('next'),'link')):'');
}
const mejoresMeses=id=>mejores(id)+hoja('Campeones de otros meses',filaMenu('go:mejores-otro-mes','star','Noviembre de 2026')+`<div class="gap">${goBtn('mejores-puntos','Cerrar','outline')}</div>`);

/* ---------- Sala, armar la mesa y mesas entre personas ---------- */
const guardadas=()=>({truco:['Truco a '+T.hasta,`Vas ${T.puntos.join(' a ')}`],chinchon:['Chinchón a 100','Tenés 24 puntos'],sudoku:['Sudoku '+NIVELES[S.nivel].toLowerCase(),'Llevás 08:42'],bochas:['Bochas a 12','Vas 7 a 5']});
// Lo que se ofrece seguir, igual en la sala y al armar ese juego.
const seguirla=ruta=>{const g=guardadas()[ruta.split('-')[0]];return `<div><b>${g[0]}</b><p class="menor">${g[1]}</p></div>${goBtn(ruta,'Seguir la partida','primary')}`};
const pestanas=(conGente,cuantas=2)=>`<div class="mode cloth"><div role="group" aria-label="Con quién jugar" class="segment parejo ${conGente?'right':''}">${btn('go:juegos','Solo','',pulsada(!conGente))}${btn(sesion()?'go:mesas':'go:mesas-sin-sesion','Con gente'+(sesion()&&cuantas?`<span class="cuenta" aria-hidden="true">${cuantas}</span>`:''),'',pulsada(conGente)+(sesion()&&cuantas?` aria-label="Con gente, ${cuantas===1?'1 mesa espera':cuantas+' mesas esperan'} gente"`:''))}</div></div>`;
const filaJuego=(a,arte,titulo,texto)=>btn('go:'+a,`<span class="dibujo" aria-hidden="true">${arte}</span><span class="texto"><h2>${titulo}</h2><p>${texto}</p></span>${icon('next')}`,'juego');
const filaChinchon=a=>filaJuego(a,abanico(['4-oro','5-oro','6-oro'],54,25),'Chinchón','De 2 a 4, a 50 o a 100');
const filaTruco=a=>filaJuego(a,abanico(['1-espada','7-oro'],58,42),'Truco','Mano a mano, a 15 o a 30');
function sala(id){
 const ruta=id==='juegos-retomar'?guardada||'truco':guardada;
 return cabecera('Sala de juegos','inicio')+franja()+pestanas(false)+`<main><div class="pad">${filaChinchon('armar-chinchon')}${filaTruco('armar-truco')}${filaJuego('armar-sudoku',mini,'Sudoku','Uno nuevo cada vez, en cuatro niveles')}${filaJuego('armar-bochas',dosBochas,'Bochas','Mano a mano, a 6 o a 12')}</div></main>`+(ruta?acciones(seguirla(ruta)):'');
}
const A={juego:'truco',nivel:1,jugadores:2,tope:1,puntos:1,tantos:1,comodines:true,flor:false,quien:0};
const hastaArmado=()=>A.puntos?30:15;
const opcion=(titulo,campo,lista)=>`<div class="opcion ${lista.length>3?'cuatro':''}" role="group" aria-label="${titulo}"><b>${titulo}</b><div class="fila">${lista.map((t,i)=>btn(`opcion:${campo}-${i}`,t,A[campo]===i?'primary':'outline',pulsada(A[campo]===i))).join('')}</div></div>`;
const interruptor=(campo,titulo,texto)=>btn('alternar:'+campo,`<span>${titulo}<small>${texto}</small></span><i class="tog"></i>`,'interruptor',pulsada(A[campo]));
function armar(id){
 const juego=id==='armar-sudoku'?'sudoku':id.startsWith('armar-bochas')?'bochas':['armar-chinchon','armar-guardada','armar-gente-chinchon'].includes(id)?'chinchon':'truco',gente=id.startsWith('armar-gente');
 // Quien ya espera para ese juego: antes que abrir otra mesa, se ofrece sentarse ahí.
 const espera={'armar-gente':['Rubén','para el truco','A 30, sin flor','truco-persona'],'armar-gente-chinchon':['Marta','para el chinchón','A 100 · falta 1 de 3','chinchon']}[id];
 const abrir=(texto,cls)=>btn('go:'+(A.quien?'esperar-codigo':'esperar-rival'),texto,cls);
 const ruta=id==='armar-guardada'?guardada||'chinchon':id==='armar-bochas-guardada'?'bochas':juegoDe(guardada)===juego&&!(juego==='truco'&&conRuben())?guardada:'';
 const primera=gente?opcion('Quién se puede sentar','quien',['Cualquiera','Con código']):opcion('Dificultad','nivel',NIVELES.slice(0,3));
 const [titulo,cartas,cuerpo]={
  sudoku:['Sudoku',null,opcion('Dificultad','nivel',NIVELES)+btn('go:mejores-tiempos',copa(COPAS[0][0],34)+'<b>Los mejores</b>'+icon('next'),'aMejores')],
  chinchon:['Chinchón',['4-oro','5-oro','6-oro','7-oro'],primera+opcion('Jugadores','jugadores',['2','3','4'])+opcion('Hasta','tope',['50','100'])+interruptor('comodines','Con comodines','50 cartas en vez de 48')],
  truco:['Truco',['1-espada','1-basto','7-espada','7-oro'],primera+opcion('Hasta','puntos',['15','30'])+interruptor('flor','Con flor','Tres del mismo palo valen 3')],
  bochas:['Bochas',null,primera+opcion('Hasta','tantos',['6','12'])]
 }[juego];
 return cabecera({sudoku:'Elegir sudoku',bochas:'Armar el partido'}[juego]||'Armar la mesa',gente?'mesas':'juegos')+franja()+`<main>${cartas?banner(cartas,'bajo'):`<div class="mesa banner bajo" style="display:grid;justify-items:center" aria-hidden="true">${juego==='bochas'?dosBochas:mini}</div>`}<div class="content"><div class="between"><h1>${titulo}</h1>${goBtn('ayuda-'+juego,'Cómo se juega')}</div>${cuerpo}</div></main>`
 +acciones(espera?`<div><b>${espera[0]} espera rival ${espera[1]}</b><p class="menor">${espera[2]}</p></div>${goBtn(espera[3],'Sentarme con '+espera[0],'primary')}${abrir('Abrir otra mesa','link')}`:gente?abrir('Abrir la mesa','primary'):ruta?seguirla(ruta)+btn('empezar:'+juego,'Empezar otra','link'):btn('empezar:'+juego,'Empezar','primary'));
}
// Lo que se ve en «Con gente» cuando no hay una mesa para elegir.
const SIN_MESAS={
 'mesas-vacias':['No hay mesas esperando','Abrí una y esperá a que se siente alguien, o pasale el código a quien quieras.'],
 'mesas-sin-conexion':['Sin conexión','No pudimos traer las mesas. Contra la máquina podés jugar igual.',()=>goBtn('mesas','Reintentar','primary')],
 'mesas-sin-sesion':['Para jugar con otros, ingresá','Contra la máquina podés jugar sin cuenta.',()=>btn('conCuenta:mesas','Ingresar','primary')],
 'mesas-propia':['Esperando rival…','Truco a 30',()=>goBtn('esperar-rival','Volver a la mesa','primary')]
};
function mesas(id){
 const libre=(quien,que,a)=>`<div class="mesaLibre"><div class="grow"><b>${quien}</b><small>${que}</small></div>${btn('go:'+a,'Sentarme','primary',`aria-label="Sentarme con ${quien}"`)}</div>`;
 const sin=SIN_MESAS[id],completa=id==='mesa-completa';
 return cabecera('Sala de juegos','inicio')+franja()+pestanas(true,sin?0:completa?1:2)+`<main>${sin?banner(['','',''],'alto'):''}<div class="content">${sin?`<h2>${sin[0]}</h2><p>${sin[1]}</p>`
 :`${completa?'<div class="notice note" role="alert">Esa mesa ya se completó. Elegí otra.</div>':''}<h2>Esperan rival</h2>${completa?'':libre('Rubén','Truco a 30, sin flor','truco-persona')}${libre('Marta','Chinchón a 100 · falta 1 de 3','chinchon')}`}</div></main>`
 +acciones(sin?.[2]?sin[2]():goBtn('mesas-abrir','Abrir una mesa','primary')+goBtn('mesa-codigo','Tengo un código'));
}
const abrirMesa=()=>mesas('mesas')+hoja('Abrir una mesa',filaChinchon('armar-gente-chinchon')+filaTruco('armar-gente'));
const mesaCodigo=()=>cabecera('Tengo un código','mesas')+franja()+`<main class="content stack"><label class="field">Código de la mesa<input id="codigo" class="campo-codigo" type="text" inputmode="numeric" maxlength="7" autocomplete="off" placeholder="000 000" aria-describedby="warning"></label><p>Te lo pasa quien abrió la mesa.</p><p id="warning" class="bad" role="alert">${route()==='mesa-codigo-error'?'No encontramos esa mesa. Revisá el código.':''}</p></main>`+acciones(btn('entrarCodigo','Sentarme a jugar','primary'));
function esperar(id){
 const codigo=id==='esperar-codigo',chinchon=A.juego==='chinchon',sentados=['Vos','Rubén','Tito'].slice(0,chinchon?A.jugadores+1:1);
 return cabecera(chinchon?'Chinchón a '+(A.tope?100:50):'Truco a '+hastaArmado())+franja()+`<main class="mesa"><div class="sillas">${codigo?'<b class="rotulo">Código de la mesa</b><div class="codigo" aria-label="4 8 2 1 6 3">482 163</div>':abanico(['','',''],84,56)}
 <div class="lugares">${sentados.map(n=>`<span class="rotulo">${n}</span>`).join('')}<span class="rotulo libre">Lugar libre</span></div></div></main>`
 +acciones(`<h2 role="status">${sentados.length>1?'Falta 1 de '+(sentados.length+1):'Esperando rival…'}</h2><p>${codigo?'Pasale el código a quien quieras que se siente.':'Cualquiera del club con cuenta puede sentarse.'}</p>${codigo?btn('compartir','Compartir el código','primary'):''}${goBtn('juegos','Cerrar la mesa',codigo?'link':'outline')}`);
}
const ingreso=()=>cabecera('Ingresar')+`<main class="login" style="padding-top:0">${banner(['12-oro','11-copa','10-espada'],'alto')}<div class="pad" style="padding-top:24px">${pendiente?.startsWith('mejores')?'<h2>Para sumar puntos, ingresá</h2><p>En las tablas se ve tu nombre con la inicial del apellido o, si hay dos iguales, el apellido entero. También podés jugar sin cuenta.</p>':'<h2>Para jugar con otros, ingresá</h2><p>En la mesa se ve solo tu nombre de pila. Contra la máquina podés jugar sin cuenta.</p>'}<div class="gap">${btn('login:google',google+'Ingresar con Google','outline')}${btn('login:apple',apple+'Ingresar con Apple','primary')}</div></div></main>`;

/* ---------- Ayuda y hojas ---------- */
const muestra=cartas=>`<div class="muestra">${cartas.map(c=>naipe(c)).join('')}</div>`;
const AYUDA={
 truco:`<h2>De qué se trata</h2><p>Cada uno recibe tres cartas. Se juegan de a una y la más alta gana la vuelta. Quien gana dos vueltas gana la mano. El partido es a 15 o a 30.</p>
 <h2>Qué carta gana</h2><p>Estas cuatro son las mejores, en este orden:</p>${muestra(['1-espada','1-basto','7-espada','7-oro'])}<p>Después vienen los 3, los 2, los 1 de copa y oro, los 12, los 11, los 10, los 7 de copa y basto, los 6, los 5 y los 4.</p>
 <h2>Si empatan</h2><p>Se llama parda. Si la primera vuelta es parda, gana quien hace la siguiente. Si empatan más adelante, gana quien hizo la primera. Si las tres son pardas, gana la mano: quien jugó primero.</p>
 <h2>Truco</h2><p>Sirve para que la mano valga más. Se puede querer, no querer o subir.</p><ul><li>Sin cantar: 1</li><li>Truco: 2</li><li>Retruco: 3</li><li>Vale cuatro: 4</li></ul><p>Si no lo quieren, sumás lo que valía antes.</p>
 <h2>Envido</h2><p>Se canta en la primera vuelta, antes de tirar tu carta. Dos del mismo palo valen 20 más sus números. El 10, el 11 y el 12 suman cero. Acá, 20 + 7 + 6 da 33:</p>${muestra(['7-espada','6-espada'])}<ul><li>Envido: 2</li><li>Real envido: 3</li><li>Falta envido: si los dos están en la primera mitad, gana el partido. Si no, lo que le falta a quien va ganando.</li></ul><p>Si empatan, gana la mano. La app canta tus tantos: no te podés equivocar.</p>
 <h2>Flor</h2><p>Solo si la mesa se armó con flor. Tres cartas del mismo palo valen 3 y no hay envido.</p>
 <h2>Irse al mazo</h2><p>Dejás la mano y el otro suma. Si te vas antes de jugar y de cantar, suma 2.</p>`,
 chinchon:`<h2>De qué se trata</h2><p>Tenés siete cartas y hay que juntarlas en juegos. Las que quedan sueltas suman puntos en contra. Quien se pasa del límite queda afuera y gana el último.</p>
 <h2>Los juegos</h2><p>Tres o cuatro cartas del mismo número:</p>${muestra(['11-copa','11-espada','11-basto'])}<p>O una escalera de tres o más del mismo palo:</p>${muestra(['4-oro','5-oro','6-oro'])}
 <h2>Tu turno</h2><ol><li>Robá una carta del mazo o la última del pozo.</li><li>Tirá una. Si robaste del pozo, esa no la podés tirar en el mismo turno.</li></ol>
 <h2>Cortar</h2><p>Con al menos un juego y hasta 5 puntos sueltos, podés cortar al tirar. Los demás muestran sus juegos y acomodan cartas sueltas en los de la mesa. La app lo hace sola.</p>
 <h2>Los puntos</h2><ul><li>Cada carta suelta vale su número.</li><li>El comodín suelto vale 20.</li><li>Si cortás con todo ligado, restás 10.</li><li>Una escalera de siete es chinchón: gana el partido. Con comodín, resta 10.</li></ul>
 <h2>El comodín</h2>${muestra(['C'])}<p>Reemplaza a cualquier carta. Va uno solo por juego y no se puede tirar.</p>`,
 sudoku:`<h2>De qué se trata</h2><p>Hay que llenar el tablero con números del 1 al 9. Ninguno se repite en la misma fila, en la misma columna ni en el mismo cuadro de 3 por 3.</p>
 <h2>Cómo se juega</h2><ol><li>Tocá una casilla vacía.</li><li>Tocá el número.</li></ol><p>Si se repite, lo marcamos en rojo y subrayado.</p>
 <h2>Ayudas</h2><ul><li><b>Notas</b> anota números chiquitos para no olvidarte.</li><li><b>Deshacer</b> vuelve un paso atrás.</li><li><b>Borrar</b> vacía la casilla.</li><li><b>Pista</b> completa una casilla que ya se puede deducir y explica por qué. Si hay un número mal puesto, primero lo marca.</li></ul><p>Todos los tableros tienen una sola solución y salen sin adivinar. Se guarda solo: podés cerrar la app y seguir después.</p>`,
 // Falta cómo se tira en la pantalla: va en «Arrimar o bochar» cuando esté elegido el gesto.
 bochas:`<h2>De qué se trata</h2><p>Cada uno tiene cuatro bochas y trata de dejarlas cerca del bochín, la bocha chiquita. Cuando se tiraron todas, termina la mano y suma quien quedó más cerca. El partido es a 6 o a 12 tantos.</p>
 <h2>El bochín</h2><p>Lo tira quien empieza y, después, quien ganó la mano anterior. Tiene que pasar la mitad de la cancha y no quedar contra el fondo ni contra las tablas. Si no vale, se pone en el centro, cerca del fondo.</p>
 <h2>A quién le toca</h2><p>Quien tiró el bochín tira la primera bocha. Después tira siempre quien va perdiendo la mano, hasta quitar el tanto o quedarse sin bochas. Si no hay ninguna que valga, tira de nuevo el mismo.</p>
 <h2>Arrimar o bochar</h2><ul><li><b>Arrimar</b> es tirarla rodando, para dejarla cerca del bochín.</li><li><b>Bochar</b> es tirarla por el aire, para sacar una bocha del otro.</li></ul>
 <h2>Los tantos</h2><p>Quien gana la mano suma uno por cada bocha suya que quedó más cerca que la mejor del otro. Acá hay dos celestes más cerca que la mejor roja, así que la celeste suma 2:</p><div class="muestra">${dosTantos}</div>
 <h2>Qué se anula</h2><ul><li>La bocha que llega al fondo sin tocar antes otra bocha o el bochín.</li><li>La que vuelve hasta la línea de tiro.</li><li>La mano entera, si el bochín vuelve hasta la mitad de la cancha. Se juega de nuevo y empieza el mismo.</li></ul><p>Pegar en la tabla del costado vale.</p>`
};
// El partido todavía no está diseñado: solo el encabezado, como en la app.
const juegoBochas=()=>cabecera('Bochas')+franja()+'<main></main>';
const ayuda=id=>cabecera('Cómo se juega',ayudaVuelta)+franja()+`<main class="reglas">${AYUDA[id.slice(6)]}</main>`;
const juegoDe=ruta=>ruta.split('-')[0];
const conPersonas=ruta=>juegoDe(ruta)==='chinchon'||conRuben();
const cierre=(clase='outline')=>goBtn(mesaActual,'Seguir jugando',clase);
const filaMenu=(a,ic,texto,cls='')=>btn(a,`<span class="ico">${icon(ic)}</span><span><b>${texto}</b></span>`,'fil '+cls);
function menuJuego(id){
 const esSudoku=id==='sudoku-menu',base=esSudoku?'sudoku':mesaActual;
 return views[base](base)+hoja(esSudoku?'Sudoku':juegoDe(base)==='truco'?'Truco':'Chinchón',filaMenu('go:ayuda-'+juegoDe(base),'note','Cómo se juega')+(esSudoku?filaMenu('go:armar-sudoku','plus','Empezar otro'):filaMenu('go:juego-retirarse','x','Retirarme','rojo'))+`<div class="gap">${goBtn(base,'Seguir jugando','primary')}</div>`);
}
function retirarse(){
 const truco=juegoDe(mesaActual)==='truco',persona=conPersonas(mesaActual);
 return views[mesaActual](mesaActual)+hoja('¿Te retirás?',`<p>${truco?`Se termina el partido y gana ${persona?'Rubén':'la máquina'}.`:'Quedás afuera y los demás siguen jugando.'}</p><div class="gap">${cierre('primary')}${btn('retirarme','Retirarme','outline bad')}</div>`);
}

const views={
 juegos:sala,'juegos-retomar':sala,
 'armar-truco':armar,'armar-chinchon':armar,'armar-sudoku':armar,'armar-gente':armar,'armar-gente-chinchon':armar,'armar-gente-sin-nadie':armar,'armar-guardada':armar,'armar-bochas':armar,'armar-bochas-guardada':armar,bochas:juegoBochas,
 mesas,'mesas-vacias':mesas,'mesa-completa':mesas,'mesas-sin-conexion':mesas,'mesas-sin-sesion':mesas,'mesas-propia':mesas,'mesas-abrir':abrirMesa,'mesa-codigo':mesaCodigo,'mesa-codigo-error':mesaCodigo,'esperar-rival':esperar,'esperar-codigo':esperar,'juegos-ingreso':ingreso,
 ...Object.fromEntries(Object.keys(TRUCO).map(k=>[k,truco])),'truco-fin-mano':trucoFinMano,
 chinchon,'chinchon-robar':chinchon,'chinchon-descarte':chinchon,'chinchon-pozo':chinchon,'chinchon-cortar':chinchon,'chinchon-fin-mano':chinchonFinMano,
 ...Object.fromEntries(Object.keys(FINALES).map(k=>[k,final])),
 sudoku,'sudoku-repetido':sudoku,'sudoku-completo':sudoku,'sudoku-pista':sudoku,'sudoku-numero-completo':sudoku,'sudoku-sin-sumar':sudoku,'sudoku-resuelto':sudokuResuelto,'sudoku-resuelto-pista':sudokuResuelto,'sudoku-resuelto-espera':sudokuResuelto,
 'mejores-tiempos':mejores,'mejores-puntos':mejores,'mejores-lejos':mejores,'mejores-pocos':mejores,'mejores-sin-nadie':mejores,'mejores-sin-conexion':mejores,'mejores-sin-sesion':mejores,'mejores-otro-mes':mejores,'mejores-meses':mejoresMeses,'sudoku-menu':menuJuego,
 'juego-menu':menuJuego,'juego-retirarse':retirarse,'ayuda-truco':ayuda,'ayuda-chinchon':ayuda,'ayuda-sudoku':ayuda,'ayuda-bochas':ayuda
};
const pages={juegos:'Sala · solo','juegos-retomar':'Sala · seguir una partida',
 'armar-truco':'Armar truco','armar-chinchon':'Armar chinchón','armar-sudoku':'Elegir sudoku','armar-gente':'Armar truco con gente','armar-gente-chinchon':'Armar chinchón con gente','armar-gente-sin-nadie':'Armar con gente · nadie espera','armar-guardada':'Armar con una partida sin terminar','armar-bochas':'Armar bochas','armar-bochas-guardada':'Armar bochas con una partida sin terminar',
 mesas:'Sala · con gente','mesas-vacias':'Con gente · nadie espera','mesa-completa':'Con gente · ya se completó','mesas-sin-conexion':'Con gente · sin conexión','mesas-sin-sesion':'Con gente · sin ingresar','mesas-propia':'Con gente · mi mesa espera','mesas-abrir':'Con gente · elegir el juego','mesa-codigo':'Tengo un código','mesa-codigo-error':'Código equivocado','esperar-rival':'Esperando rival','esperar-codigo':'Esperando con código','juegos-ingreso':'Jugar sin sesión',
 truco:'Truco','truco-pedido':'Truco con pedido en curso','truco-persona':'Truco contra una persona','truco-envido':'Canto · envido','truco-real-envido':'Canto · real envido','truco-falta-envido':'Canto · falta envido','truco-tantos':'Envido ganado','truco-canto':'Canto · truco','truco-mi-canto':'Esperando respuesta','truco-retruco':'Canto · retruco','truco-vale-cuatro':'Canto · vale cuatro','truco-mi-flor':'Tenés flor','truco-flor':'Canto · flor','truco-flor-rival':'Flor del rival','truco-achico':'Con flor me achico','truco-contraflor':'Canto · contraflor','truco-contraflor-resto':'Canto · contraflor al resto',
 'truco-tiempo':'Tiempo por vencer','truco-maquina':'Jugó la máquina por vos','truco-maquina-rival':'Jugó la máquina por el rival','truco-sin-conexion':'Truco sin conexión','truco-reconectando':'Truco reconectando','truco-fin-mano':'Truco · fin de mano','truco-ganado':'Truco ganado','truco-perdido':'Truco perdido','truco-rival-retirado':'El rival se retiró','truco-perdido-tiempo':'Perdido por tiempo','truco-retirado':'Te retiraste',
 chinchon:'Chinchón','chinchon-robar':'Chinchón · robar','chinchon-descarte':'Chinchón · descarte','chinchon-pozo':'Chinchón · del pozo','chinchon-cortar':'Chinchón · cortar','chinchon-fin-mano':'Chinchón · fin de mano','chinchon-ganado':'Chinchón ganado','chinchon-perdido':'Chinchón perdido',
 sudoku:'Sudoku','sudoku-repetido':'Sudoku · repetido','sudoku-completo':'Sudoku · completo con error','sudoku-pista':'Sudoku · pista','sudoku-numero-completo':'Sudoku · número completo','sudoku-sin-sumar':'Sudoku · sin ingresar','sudoku-resuelto':'Sudoku resuelto','sudoku-resuelto-pista':'Sudoku resuelto · con pistas','sudoku-resuelto-espera':'Sudoku resuelto · sin conexión','mejores-tiempos':'Los mejores · tiempos','mejores-puntos':'Los mejores · puntos del mes','mejores-lejos':'Los mejores · fuera de los diez','mejores-pocos':'Los mejores · uno solo','mejores-sin-nadie':'Los mejores · sin nadie','mejores-sin-conexion':'Los mejores · sin conexión','mejores-sin-sesion':'Los mejores · sin ingresar','mejores-otro-mes':'Los mejores · otro mes','mejores-meses':'Los mejores · elegir el mes','sudoku-menu':'Menú del sudoku','juego-menu':'Menú del juego','juego-retirarse':'Retirarse','ayuda-truco':'Ayuda del truco','ayuda-chinchon':'Ayuda del chinchón','ayuda-sudoku':'Ayuda del sudoku','ayuda-bochas':'Ayuda de las bochas'};
const seSienta=()=>[A.juego==='chinchon'?['chinchon','Se sienta Marta']:['truco-persona','Se sienta Rubén']];
const outcomes={
 truco:[['truco','Repartir de nuevo']],get 'truco-mi-canto'(){return [['rival:quiere','Quiere'],...T.pide<4?[['rival:sube','Sube a '+ESCALA[T.pide+1].toLowerCase()]]:[],['rival:no','No quiere']]},
 'truco-tiempo':[['truco-maquina','Se termina el tiempo']],'truco-reconectando':[['truco-persona','Vuelve la conexión']],get 'truco-persona'(){return [['truco-sin-conexion','Se corta la red'],...T.vale===1&&!T.ocupado?[['truco-tiempo','Queda poco tiempo']]:[],['truco-rival-retirado','Rubén se retira']]},
 get 'esperar-rival'(){return seSienta()},get 'esperar-codigo'(){return seSienta()},chinchon:[['chinchon-robar','Te toca']]
};

/* ---------- Movimiento. Duraciones y curva en NOTAS.md ---------- */
const curva='cubic-bezier(.2,0,0,1)',$=s=>app.querySelector(s),$$=s=>[...app.querySelectorAll(s)];
const caja=el=>el.getBoundingClientRect();
const salto=(el,de)=>{const a=caja(el);return `translate(${de.x+de.width/2-a.x-a.width/2}px,${de.y+de.height/2-a.y-a.height/2}px) scale(${de.width/a.width})`};
const lugar=el=>Object.assign(caja(el),{giro:getComputedStyle(el.querySelector('.giro')).transform});
function mover(el,de,ms,delay=0,capa=8){
 if(!el||reduce.matches)return;
 const tiempo={duration:ms,delay,easing:curva,fill:'backwards'};
 el.style.zIndex=capa;
 el.animate([{transform:salto(el,de)},{transform:'none'}],tiempo).onfinish=()=>el.style.zIndex='';
 if(de.giro)el.querySelector('.giro').animate([{transform:de.giro},{}],tiempo);
}
// La mesa se dibuja entera de nuevo: cada carta en la mano va de donde estaba a su lugar nuevo.
function acomodar(cambio,ms=260){
 const enMano=()=>$$('.dorsos .naipe,.mano .naipe,.siete .naipe').map((el,i)=>[el.getAttribute('aria-label')?.split(',')[0]||i,el]);
 const antes=new Map(enMano().map(([carta,el])=>[carta,lugar(el)]));
 cambio();
 enMano().forEach(([carta,el])=>antes.has(carta)&&mover(el,antes.get(carta),ms,0,''));
}
function voltear(el,delay=0){
 if(!el||reduce.matches)return;
 const tapa=document.createElement('span');tapa.className='reverso';tapa.innerHTML=back();
 el.querySelector('.giro').append(tapa);
 tapa.animate([{transform:'scaleX(1)'},{transform:'scaleX(0)'}],{duration:110,delay,easing:'ease-in',fill:'both'}).onfinish=()=>tapa.remove();
 el.querySelector('.cara').animate([{transform:'scaleX(0)'},{transform:'scaleX(1)'}],{duration:110,delay:delay+110,easing:'ease-out',fill:'backwards'});
}
// Las cartas salen y vuelven al borde de arriba de la mesa, donde está quien reparte.
const reparte=()=>{const m=caja($('main'));return {x:m.x+m.width/2-28,y:m.y-60,width:56,height:86}};
function repartir(){$$('.mano .naipe,.siete .naipe').forEach((el,i)=>{mover(el,reparte(),240,i*70);voltear(el,i*70+200)})}
function juntar(fin){
 const cartas=$$('main .naipe'),de=reparte();
 if(reduce.matches)return fin();
 cartas.forEach((el,i)=>{const giro=i*Math.min(30,240/cartas.length);el.animate([{transform:'none',opacity:1},{opacity:1,offset:.7},{transform:salto(el,de),opacity:0}],{duration:300,delay:giro,easing:curva,fill:'both'})});
 luego(560,fin);
}
// Un cambio de pantalla cancela lo que estaba por pasar en la mesa.
const luego=(ms,fn)=>{const v=version;setTimeout(()=>v===version&&fn(),ms)};

function trasBaza(){
 const gana=quienMano(T.bazas);
 if(gana!==null)return luego(900,()=>terminar(gana>0?0:1,T.vale>1?ESCALA[T.vale]+' querido':'Mano, sin cantar truco',T.vale));
 // Sale quien ganó la baza; en la parda sale la mano, que en el ejemplo es quien usa la app.
 if(quienBaza(T.bazas.at(-1))<0)return luego(700,()=>jugarRival(true));
 T.ocupado=false;draw(true);
}
function jugarRival(sale){
 const de=$$('.dorsos .naipe').at(-1),origen=de?lugar(de):reparte(),c=T.suyas.shift();
 if(sale)T.bazas.push([c,'']);else T.bazas.at(-1)[0]=c;
 if(sale)T.ocupado=false;
 acomodar(()=>draw(true));
 const el=$$('.baza').at(-1).querySelector('.suya');
 mover(el,origen,260);voltear(el,260);announce(`${rival()} jugó ${nombre(c)}`);
 if(!sale)trasBaza();
}
function jugar(i){
 if(!TRUCO[route()]?.libre||T.ocupado)return;
 const de=lugar($$('.mano .naipe')[i]),c=T.mias.splice(i,1)[0],responde=T.bazas.at(-1)&&!T.bazas.at(-1)[1];
 if(responde)T.bazas.at(-1)[1]=c;else T.bazas.push(['',c]);
 T.ocupado=true;acomodar(()=>draw(true));
 mover($$('.baza').at(-1).querySelector('.mia'),de,260);announce('Jugaste '+nombre(c));
 if(responde)trasBaza();else luego(600,()=>jugarRival(false));
}
function robar(donde){
 const de=caja($$('.monton')[donde==='pozo'?1:0]);
 C.delPozo=donde==='pozo';C.robada=C.delPozo?C.pozo.pop():delMazo();C.sel='';
 acomodar(()=>navigate(C.delPozo?'chinchon-pozo':'chinchon-descarte'));
 mover($('.robada'),de,260);if(!C.delPozo)voltear($('.robada'),260);
}
function sacarElegida(){
 C.mano=[...C.mano,C.robada].filter(c=>c!==C.sel);C.pozo.push(C.sel);C.robada=C.sel='';
 C.mano=[...juegosDe(C.mano).flat(),...sueltasDe(C.mano)];
}

const mesa=id=>!!TRUCO[id]||['chinchon','chinchon-robar','chinchon-descarte','chinchon-pozo','chinchon-cortar','sudoku'].includes(id);
const deCuenta=id=>TRUCO[id]?.ej?.mesa==='truco-persona'||['mesas','mesas-vacias','mesa-completa','mesas-propia','mesas-abrir','armar-gente','armar-gente-chinchon','armar-gente-sin-nadie','mesa-codigo','mesa-codigo-error','esperar-rival','esperar-codigo','truco-rival-retirado','truco-perdido-tiempo','truco-retirado'].includes(id);
// Prepara los datos de ejemplo antes de dibujar. `externa`: se llegó con el selector o con el enlace.
function preparar(id,externa){
 const antes=ultima;ultima=id;version++;
 if(id.startsWith('ayuda-')){if(!antes.startsWith('ayuda-'))ayudaVuelta=externa?'juegos':antes==='sudoku-menu'?'sudoku':antes==='juego-menu'?mesaActual:antes}
 // Sentarse con otras personas empieza de cero, aunque haya una partida guardada.
 const nueva=['truco-persona','chinchon'].includes(id)&&/^(mesa|esperar|juegos-ingreso|armar-gente)/.test(antes);
 // La partida queda guardada al salir por cualquier lado: la sala, el pedido o su pago.
 if(externa||mesa(id)||FINALES[id])guardada='';
 else if(mesa(antes))guardada=['sudoku-repetido','sudoku-pista','sudoku-numero-completo'].includes(antes)?'sudoku':antes;
 // La espera y lo que empieza después son del juego que se armó. Los enlaces abren un ejemplo de cada uno.
 if(['armar-chinchon','armar-guardada','armar-gente-chinchon'].includes(id)||externa&&id==='esperar-codigo')A.juego='chinchon';
 else if(['armar-truco','armar-gente','armar-gente-sin-nadie'].includes(id)||externa&&id==='esperar-rival')A.juego='truco';
 if(id!=='armar-sudoku'&&A.nivel===3)A.nivel=1;
 if(mesa(id)&&id!=='sudoku')mesaActual=id;
 if(externa)T=ejemplo(id);
 else if(nueva&&id==='truco-persona')T=nuevaMano({...PERSONA,puntos:[0,0],...antes.startsWith('esperar')?{hasta:hastaArmado(),flor:A.flor}:{}});
 else if(id==='truco-maquina')T={...ejemplo(id),puntos:T.puntos};
 else if(id==='truco-tiempo'&&antes==='truco-persona')T.canto=id;
 // Atrás no vuelve a jugar una mano que ya se anotó.
 else if(TRUCO[id]&&T.fin!==null)T=nuevaMano(T.puntos.some(p=>p>=T.hasta)?{mesa:T.mesa,nivel:T.nivel}:T);
 if(id==='truco-fin-mano'&&T.fin===null||id==='truco-tantos'&&!T.tanto)T=ejemplo(id);
 if(id==='juego-retirarse'&&externa)mesaActual='truco-persona';
 if(externa&&id==='juego-menu')mesaActual='truco';
 if((externa||nueva)&&id.startsWith('chinchon')){C=nuevoChinchon();corte=null}
 else if(corte&&mesa(id)&&id.startsWith('chinchon')){C=nuevoChinchon();corte=null}
 if(['chinchon-descarte','chinchon-cortar'].includes(id)&&!C.robada)C.robada=delMazo();
 if(id==='chinchon-pozo'&&!C.robada){C.robada=C.pozo.pop();C.delPozo=true}
 if(id==='chinchon-cortar'&&!C.sel)C.sel=C.robada;
 if(externa&&id.startsWith('sudoku')){
  S=nuevoSudoku();
  if(id==='sudoku'){S.lapiz=true}
  if(id==='sudoku-repetido'){S.sel=40;S.n[40]=8}
  if(id==='sudoku-pista'){const p=buscarPista();S.sel=p.i;S.n[p.i]=p.d;S.pista=p}
  if(id==='sudoku-numero-completo')[...SOLUCION].forEach((d,i)=>{if(d==='5')S.n[i]=5});
  if(id==='sudoku-completo'){S.n=[...SOLUCION].map(Number);S.notas={};S.sel=40;S.n[40]=8}
  if(id.startsWith('sudoku-resuelto')){S.n=[...SOLUCION].map(Number);S.notas={}}
 }
}
let ultima='juegos',alEntrar=null;
function entrar(id,externa){
 if($('.hoja')){[...app.children].forEach(el=>el.inert=!el.matches('.hoja'));$('.hoja button').focus({preventScroll:true});if(!reduce.matches){$('.hoja').animate([{backgroundColor:'transparent'},{}],220);$('.hoja>div').animate([{transform:'translateY(100%)'},{transform:'none'}],{duration:300,easing:curva})}}
 if(alEntrar==='repartir'||id==='truco'&&externa)repartir();
 alEntrar=null;
 // Si se salió mientras jugaba el rival, la mano sigue al volver.
 if(TRUCO[id]?.libre&&T.ocupado){if(T.bazas.at(-1)[0])trasBaza();else luego(600,()=>jugarRival(false))}
}
function actuar(act,arg){
 switch(act){
 case 'conCuenta':if(sesion())navigate(arg);else{pendiente=arg;navigate('juegos-ingreso')}return true;
 case 'opcion':{const [campo,i]=arg.split('-');A[campo]=Number(i);draw(true);return true}
 case 'alternar':A[arg]=!A[arg];draw(true);return true;
 case 'empezar':
  T=nuevaMano({puntos:[0,0],hasta:hastaArmado(),flor:A.flor,nivel:A.nivel});C=nuevoChinchon();S=nuevoSudoku(A.nivel);
  if(!['sudoku','bochas'].includes(arg))alEntrar='repartir';
  navigate(arg==='chinchon'?'chinchon-robar':arg);return true;
 case 'otraMano':
  alEntrar='repartir';
  juntar(()=>{if(route()==='chinchon-fin-mano'){C=nuevoChinchon();navigate('chinchon-robar')}else{T=nuevaMano(T);navigate(T.mesa)}});return true;
 case 'cantar':cantar(arg);return true;
 case 'contestar':contestar(arg==='si');return true;
 case 'rival':contestaRival(arg);return true;
 case 'seguir':navigate(T.canto&&T.canto!==route()?T.canto:T.mesa);return true;
 case 'mazo':irseAlMazo();return true;
 case 'jugar':jugar(Number(arg));return true;
 case 'robar':robar(arg);return true;
 case 'tocar':if(!C.robada)return true;C.sel=C.sel===arg?'':arg;acomodar(()=>draw(true),200);return true;
 case 'tirar':{const de=lugar($('.elegida'));sacarElegida();acomodar(()=>navigate('chinchon'));mover($('.tapa-pozo'),de,260);announce('Tiraste '+nombre(C.pozo.at(-1)));return true}
 case 'cortar':sacarElegida();corte=C.mano;navigate('chinchon-fin-mano');return true;
 case 'ordenar':announce('Tus cartas ya están ordenadas');return true;
 case 'retirarme':navigate(juegoDe(mesaActual)==='chinchon'||!conPersonas(mesaActual)?'juegos':'truco-retirado');guardada='';draw();return true;
 case 'compartir':announce('Se abre el menú para compartir del teléfono');return true;
 case 'entrarCodigo':{
  const v=app.querySelector('#codigo').value.replace(/\D/g,'');
  if(v==='482163')navigate('truco-persona');else warn('codigo',v.length===6?'No encontramos esa mesa. Revisá el código.':'Escribí los 6 números del código.');return true;
 }
 case 'mejorNivel':B.nivel=Number(arg);if(route()==='mejores-tiempos')draw(true);else navigate('mejores-tiempos');return true;
 case 'casilla':S.sel=Number(arg);S.pista=null;draw(true);return true;
 case 'numero':case 'borrar':{
  const i=S.sel,n=Number(arg)||0;
  if(i<0||FIJOS[i]!=='0'){announce('Ese número viene con el tablero');return true}
  if(!n&&!S.n[i]&&!S.notas[i])return true;
  cambiar(()=>{if(n&&S.lapiz){const a=S.notas[i]||[];S.n[i]=0;S.notas[i]=a.includes(n)?a.filter(x=>x!==n):[...a,n].sort()}else{S.n[i]=n;delete S.notas[i]}});return true;
 }
 case 'lapiz':S.lapiz=!S.lapiz;draw(true);return true;
 case 'deshacer':S.pista=null;[S.n,S.notas]=JSON.parse(S.pasos.pop());draw(true);return true;
 case 'pista':{
  const p=buscarPista();
  if(!p)return true;
  S.sel=p.i;
  if(p.d)cambiar(()=>{S.n[p.i]=p.d;delete S.notas[p.i];S.pista=p});else{S.pista=p;draw(true)}
  announce(p.titulo+' '+p.texto);return true;
 }
 }
 return false;
}
// Tocar afuera de la hoja o Escape vuelve a la partida.
function cerrar(){
 if(route()==='cuenta-cerrar-sesion'){navigate('cuenta');return true}
 if(!['juego-menu','juego-retirarse','sudoku-menu','mejores-meses','mesas-abrir'].includes(route()))return false;
 navigate({'sudoku-menu':'sudoku','mejores-meses':'mejores-puntos','mesas-abrir':'mesas'}[route()]||mesaActual);return true;
}
// Cerrar sesión en plena partida con otras personas la pierde: se pregunta con la misma hoja.
const cerrarSesion=()=>hoja('¿Cerrar sesión?',`<p>Si cerrás sesión, perdés la partida.</p><div class="gap">${goBtn('cuenta','Seguir jugando','primary')}${btn('logout:si','Cerrar sesión','outline bad')}</div>`);
const enPartida=()=>!!guardada&&guardada!=='sudoku'&&conPersonas(guardada);
const olvidar=()=>{guardada=''};
return {cerrarSesion,enPartida,olvidar,views,pages,outcomes,preparar,entrar,actuar,cerrar,mesa,deCuenta,pendiente:()=>pendiente};
}
