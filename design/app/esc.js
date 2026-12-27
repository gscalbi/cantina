function createScenes({ink,path,oval,group,many,plate,fries,food,crest,mila,wheat}) {
// Escenas propias, con el trazo de los platos de la app. viewBox 320×200.
const sky='#35c8f0',navy='#2c5570',skin='#e9ab7c',steel='#dcebf2';
const svg=(body,cls='',vb='0 0 320 200')=>`<svg class="esc ${cls}" viewBox="${vb}" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${body}</svg>`;
const limb=(d,c,w)=>`<path d="${d}" fill="none" stroke="${ink}" stroke-width="${w+5}"/><path d="${d}" fill="none" stroke="${c}" stroke-width="${w}"/>`;
const mesa=y=>`<g><clipPath id="m${y}"><rect y="${y}" width="320" height="200"/></clipPath><g clip-path="url(#m${y})"><rect y="${y}" width="320" height="80" fill="#f4fcff"/>${Array.from({length:10},(_,i)=>`<rect x="${i*36-8}" y="${y}" width="18" height="80" fill="#00bdea" opacity=".2"/>`).join('')}<rect y="${y+16}" width="320" height="16" fill="#00bdea" opacity=".2"/></g></g>`;
const humo=(x,y,s=1)=>`<g transform="translate(${x} ${y}) scale(${s})">${[0,1,2].map(i=>`<path class="humo" style="animation-delay:${-i*.8}s" d="M${i*22-22} 0q-9-11 0-22t0-22" fill="none" stroke="#9cc3d2" stroke-width="6"/>`).join('')}</g>`;
const platoDe=(id,x,y,s)=>`<g transform="translate(${x} ${y}) scale(${s})">${plate}${['mila','pollo','bife'].includes(id)?fries:''}${food[id]}</g>`;
const papel=(papeles=['#ffffff',sky,'#d7f4fd','#ffbd49'])=>Array.from({length:22},(_,i)=>`<rect class="papel" x="${(i*47)%310+5}" y="-12" width="${6+i%3*2}" height="${9+i%4*2}" rx="1.5" fill="${papeles[i%4]}" stroke="${ink}" stroke-width="1.2" style="animation-delay:${-(i*.37)%3.4}s;animation-duration:${2.6+i%5*.35}s"/>`).join('');
const chispas=many([[62,60],[258,54],[238,112],[78,116]],(x,y,i)=>`<path class="chispa" style="animation-delay:${i*.3}s" d="M${x} ${y-10}q1 9 10 10-9 1-10 10-1-9-10-10 9-1 10-10Z" fill="#ffbd49" stroke="${ink}" stroke-width="1.8"/>`);

function escRecibido(){return svg(`
 <clipPath id="cp"><rect x="60" y="33" width="200" height="170"/></clipPath>
 <g clip-path="url(#cp)"><g class="comanda">
 ${path('M100 20h120v160l-10 8-10-8-10 8-10-8-10 8-10-8-10 8-10-8-10 8-10-8-10 8-10-8Z','#fff',3)}
 <image href="${crest}" x="144" y="56" width="32" height="34"/>
 ${[[104,64],[119,86],[134,50]].map(([y,w],i)=>`<path class="renglon" style="animation-delay:${.9+i*.28}s" d="M118 ${y}h${w}" stroke="${i?'#8aa7b5':ink}" stroke-width="${i?5:7}" fill="none" pathLength="1"/>`).join('')}
 <path d="M118 147h56" stroke="${ink}" stroke-width="2" stroke-dasharray="2 6"/>
 <g class="sello">${oval(192,156,16,16,sky,3)}<path d="M184 156l6 6 11-12" fill="none" stroke="${ink}" stroke-width="4"/></g>
 </g></g>
 ${path('M66 14h188q8 0 8 8v10q0 8-8 8H66q-8 0-8-8V22q0-8 8-8Z','#2c5570',3)}<path d="M92 30h136" stroke="${ink}" stroke-width="5"/><circle class="luz" cx="78" cy="26" r="4" fill="#7ff0a8"/>`,'recibido')}

function escCocina(id='mila'){
 const vuela=id==='mila'?`<g class="vuelta" style="transform-origin:140px 102px"><g transform="translate(78 62) scale(.62 .5)">${mila}</g></g>`:`<g class="vuelta" style="transform-origin:140px 102px"><g transform="translate(66 54) scale(.74 .6)">${food[id]}</g></g>`;
 const papas=(['mila','pollo','bife'].includes(id)?[[102,-10],[122,8],[158,-6],[178,12],[142,0]]:[]).map(([x,d],i)=>`<g class="papa" style="animation-delay:${i*.05}s;--dx:${d}px;--r:${i%2?200:-240}deg;transform-origin:${x}px 116px"><g transform="translate(${x-14} 116) rotate(${i*37}) scale(.72)">${path('M0 0v-8h40l3 4v8H3z','#ffbe3e',2.4)}${path('M0-8h40v7H0z',wheat,1.6)}</g></g>`).join('');
 return svg(`${humo(140,52,.9)}
 <g class="llamas">${[96,122,148,174].map((x,i)=>`<path class="llama" style="animation-delay:${-i*.17}s;transform-origin:${x}px 184px" d="M${x} 185q-17-2-15-17 1-10 8-16 1 7 5 8-2-12 5-19 2 10 8 15 7 7 5 15-2 13-16 14Z" fill="${i%2?'#ffbd49':'#f28a2e'}" stroke="${ink}" stroke-width="2.4"/>`).join('')}</g>
 <path d="M66 187h142" stroke="${ink}" stroke-width="6"/>
 <g class="sarten">${papas}${vuela}
 ${path('M206 121l84-17q10-1 11 6t-8 9l-83 17Z','#eb5634',3)}${path('M68 116h144q0 36-34 36h-76q-34 0-34-36Z',navy,3)}<path d="M84 128q4 14 20 15" stroke="#7fb0c8" stroke-width="5" fill="none"/>${path('M62 112h156v9H62Z','#3d6d8a',3)}</g>`,'cocina')}

const listoTapa=(id='mila')=>svg(`
  ${mesa(150)}
  <g transform="translate(60 46)">${plate}</g>
  <g class="sorpresa">
    <g transform="translate(84 63) scale(.76)">${['mila','pollo','bife'].includes(id)?fries:''}${food[id]}</g>
  </g>
  <g class="vapor">${humo(160,62,.7)}</g>
  <g class="tapa">
    ${oval(160,128,82,49,'#b9d3de',3)}
    ${path('M83 123C83 73 113 38 160 38S237 73 237 123A77 44 0 0 1 83 123Z',steel,3)}
    ${path('M188 45C246 98 198 171 105 152A75 43 0 0 0 235.5 123Q235 65 188 45Z','#b9d3de',0)}
    ${path('M104 99Q110 72 134 61','none',9,'white')}
    ${oval(102,114,4,5,'white',0)}
    ${oval(160,49,19,7,'#b9d3de',0)}
    ${path('M153 31H167L169 45Q160 51 151 45Z','#b9d3de',3)}
    ${oval(160,28,14,10,sky,3)}
    ${path('M154 26Q156 23 161 23','none',3,'white')}
  </g>
  <g class="brillos">${chispas}</g>`,'listo');
const escListo=listoTapa;

function escEntregado(id='mila'){return svg(`${mesa(150)}${papel()}
 <g class="llega"><g transform="translate(0 4)">${path('M34 66v26q0 7 7 9l-3 54q4 7 9 0l-3-54q8-2 8-9V66h-4l-1 22h-3l-1-22h-3l-1 22h-3l-1-22Z','#fff',2.6)}${path('M286 64q-15 12-13 52h9l-2 40q5 8 9 0Z','#fff',2.6)}</g>${platoDe(id,60,34,1)}</g>${humo(160,44,.75)}`,'entregado')}

// Reparto en moto.
const ruedaM=x=>`${oval(x,158,24,24,'#24333d',3)}${oval(x,158,13,13,'#dcebf2',2.4)}<g class="gira" style="transform-origin:${x}px 158px">${[0,60,120].map(a=>`<path d="M${x-11} 158h22" transform="rotate(${a} ${x} 158)" stroke="#7d9aa8" stroke-width="3"/>`).join('')}</g>${oval(x,158,3.6,3.6,ink,0)}`;
const moto=()=>`<g class="moto">
 <g class="caja">${path('M40 44h66q6 0 6 6v54q0 6-6 6H40q-6 0-6-6V50q0-6 6-6Z','#fff',3)}<path d="M35.5 64h75v26h-75Z" fill="${sky}"/><path d="M34 64h78M34 90h78" stroke="${ink}" stroke-width="2.4"/>${oval(73,77,17,17,'#fff',2.4)}<image href="${crest}" x="61" y="64" width="24" height="26"/></g>
 <path d="M44 114h76M58 114l12 18" stroke="${ink}" stroke-width="5" fill="none"/>
 ${path('M58 160q-14 1-14 7t12 4l34-2v-9Z','#b9d3de',2.6)}
 ${ruedaM(92)}${ruedaM(242)}
 ${limb('M216 92L242 158','#b9d3de',5)}
 ${path('M214 142q6-18 28-18 22 1 28 21-10-9-27-9-16 0-29 6Z',sky,3)}
 ${limb('M152 78L182 92L206 84','#1fa9d2',9)}
 ${path('M62 138q4-24 34-25h58q8 1 9 12l3 18h28l9-58q2-7 9-6 7 1 7 9l-9 64q-1 9-11 9H128q-6-22-34-23-20 0-32 0Z',sky,3)}
 ${path('M196 92l10-1-8 54h-9Z','#fff',2.4)}
 <path d="M130 128h26" stroke="#fff" stroke-width="5"/>
 ${path('M88 112q0-9 10-9h54q12 0 13 9 0 4-5 4H94q-6 0-6-4Z','#24333d',3)}
 ${oval(219,92,8,9,'#ffe28a',2.8)}<path d="M206 82l-8-10" stroke="${ink}" stroke-width="5"/>${oval(196,66,7,5,'#dcebf2',2.4)}
 <path d="M196 84h15" stroke="${ink}" stroke-width="8"/>
 ${limb('M140 104L178 112L180 146',navy,14)}${path('M171 144h16q12 2 13 9h-29Z','#fff',2.8)}<path d="M171 153h29" stroke="#eb5634" stroke-width="3.4"/>
 <g class="torso">
 ${path('M150 44h14v12h-14Z',skin,2.4)}
 <clipPath id="cam"><path d="M147 50q7 5 18 2 9 4 8 16l-6 40q-20 5-42-2 2-34 12-48 4-6 10-8Z"/></clipPath>
 ${path('M147 50q7 5 18 2 9 4 8 16l-6 40q-20 5-42-2 2-34 12-48 4-6 10-8Z',sky,0)}
 <path d="M122 100L178 74" stroke="#fff" stroke-width="13" clip-path="url(#cam)"/>
 ${path('M147 50q7 5 18 2 9 4 8 16l-6 40q-20 5-42-2 2-34 12-48 4-6 10-8Z','none',3)}
 <path d="M147 50q8 8 18 2" stroke="#fff" stroke-width="4" fill="none"/>
 ${limb('M168 82L183 91L203 84',skin,8)}
 ${path('M143 60q8-7 17 0l17 17-10 15-19-14q-9-8-5-18Z',sky,3)}<path d="M174 79l-7 11" stroke="#fff" stroke-width="5"/>
 ${oval(204,84,6,6,skin,2.6)}
 ${oval(161,30,16,16,skin,3)}
 ${path('M140 34q-4-27 22-28 20 0 22 18l-14 2-3 8-7 1-2 10q-15 2-18-11Z',sky,3)}<path d="M144 17q14-9 36-2" stroke="#fff" stroke-width="5" fill="none"/>
 ${path('M168 17l17 1q4 6 3 14l-19-1Z','#dff5fc',2.4)}
 <path d="M168 40q5 1 7-2" stroke="${ink}" stroke-width="2.4" fill="none"/></g></g>`;
const casita=(x,y,c,t)=>`${path(`M${x} ${y}v-40h54v40Z`,c,2.4)}${path(`M${x-6} ${y-38}l33-24 33 24Z`,t,2.4)}${path(`M${x+20} ${y}v-20h14v20Z`,'#fff',2)}`;
const arbol=(x,y)=>`<path d="M${x} ${y}v-26" stroke="${ink}" stroke-width="5"/>${path(`M${x-17} ${y-24}q-8-16 6-22 2-16 13-14 14 0 13 16 12 10 0 20Z`,'#7cc79a',2.4)}`;
const calle=(vel=1)=>`<g class="fondo" style="animation-duration:${9/vel}s;opacity:.62">${[0,360].map(o=>`<g transform="translate(${o} 0)">${casita(20,176,'#fff','#8fd9ee')}${arbol(104,176)}${casita(150,176,'#e1f6fd','#f0a48f')}${arbol(236,176)}${casita(276,176,'#fff','#ffd88a')}</g>`).join('')}</g>
 <path d="M0 183h320" stroke="${ink}" stroke-width="3"/><path class="ruta" d="M-40 193h420" stroke="#9cc3d2" stroke-width="4" stroke-dasharray="22 18"/>`;
const escCamino=()=>svg(`${calle()}${[0,1,2].map(i=>`<path class="viento" style="animation-delay:${i*.3}s" d="M${2+i*5} ${64+i*24}h${20-i*4}" stroke="#7ccbe3" stroke-width="4" fill="none"/>`).join('')}${[0,1,2].map(i=>`<circle class="escape" style="animation-delay:${i*.3}s" cx="42" cy="166" r="7" fill="#fff" stroke="#9cb6c2" stroke-width="2"/>`).join('')}<g class="salta">${moto()}</g>`,'camino');
const propia=(st,id='mila',retiro=false)=>[escRecibido,()=>escCocina(id),()=>retiro?escListo(id):escCamino(),()=>escEntregado(id)][st]();

return {propia,papel};
}
