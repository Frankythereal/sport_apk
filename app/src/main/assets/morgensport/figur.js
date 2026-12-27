/* Zeichnet die Figur im Studiolicht, arbeitende Muskeln in Mint. Welt: x vorn, y oben, z rechts, in cm. */
{
const add=(a,b,s=1)=>[a[0]+b[0]*s,a[1]+b[1]*s,a[2]+b[2]*s],sub=(a,b)=>add(a,b,-1),dot=(a,b)=>a[0]*b[0]+a[1]*b[1]+a[2]*b[2];
const cross=(a,b)=>[a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]];
const nrm=a=>{const l=Math.hypot(...a)||1;return[a[0]/l,a[1]/l,a[2]/l]},rad=d=>d*Math.PI/180;
/* Achsenkreuz aus Längsachse y und Vorwärtsrichtung f */
const fr=(y,f)=>{y=nrm(y);const x=nrm(add(f,y,-dot(f,y)));return[x,y,cross(x,y)]};
const to=(o,R,v)=>add(add(add(o,R[0],v[0]),R[1],v[1]),R[2],v[2]);
const L1=46,L2=43.5,A1=30,A2=27;
/* Ruhepose, passend zu body.js */
const rest=[],u35=s=>[0,-Math.cos(rad(35)),s*Math.sin(rad(35))],I=[[1,0,0],[0,1,0],[0,0,1]];
rest[0]=[[0,96.5,0],I];rest[1]=[[0,117.5,0],I];rest[2]=[[0,156,0],I];
[1,-1].forEach((s,i)=>{const b=3+i*6,u=u35(s),R=fr(u.map(v=>-v),[1,0,0]),S=[0,147,18.5*s],E=add(S,u,A1),W=add(E,u,A2),H=[0,96.5,9.5*s],K=[0,50.5,10*s],A=[-.5,7,10*s];
 rest[b]=[S,R];rest[b+1]=[E,R];rest[b+2]=[W,R];rest[b+3]=[H,fr(sub(H,K),[1,0,0])];rest[b+4]=[K,fr(sub(K,A),[1,0,0])];rest[b+5]=[A,I]});

/* Pose: h Hüfte, t Rumpfwinkel, c Krümmung, w Drehung, n Kopf, fr/fl Füße [x,y,z,Neigung], hr/hl Hände, e Ellbogenrichtung, g Hand am Boden */
const S0={h:[0,96.3],t:90,c:0,w:0,n:0,fr:[0,7,10,0],fl:[0,7,10,0],hr:[3,91,25],hl:[3,91,25],e:[-1,0,.35],g:[0,0],d:.7,p:.12};
const Q=(o,b=S0)=>({...b,...o});
const plank=Q({h:[84.5,44.5],t:18,c:0,n:14,fr:[0,17,9,78],fl:[0,17,9,78],hr:[131,4,23],hl:[131,4,23],e:[-1,.1,.7],g:[1,1],d:.5,p:.05});
const low=Q({h:[88.5,21],t:2.5,n:16,d:.65,p:.12},plank);
const fold=Q({h:[-9,95.3],t:-60,c:-20,n:-10,hr:[27,4,17],hl:[27,4,17],e:[-.3,.2,1],g:[1,1],d:.8,p:0});
const w1=Q({h:[10,90],t:-40,c:-14,fr:[0,12,10,25],fl:[0,12,10,25],hr:[66,4,18],hl:[40,4,18],d:.32,p:0},fold);
const w2=Q({h:[42,73],t:-13,c:-6,fr:[0,15,10,50],fl:[0,15,10,50],hr:[80,4,20],hl:[101,4,20],d:.32,p:0},fold);
const dog=Q({h:[55,81],t:-46,c:0,n:-4,fr:[0,12,9,25],fl:[0,12,9,25],e:[-.3,0,1],d:.75,p:.25},plank);
const bent=Q({h:[-7,94.5],t:-34,c:-12,n:0,hr:[24,13,7],hl:[24,13,7],e:[-.4,0,1],d:.95,p:.22});
const sq=Q({h:[-27,50],t:60,c:-3,n:14,fr:[0,7,17,0],fl:[0,7,17,0],hr:[5,20,11],hl:[5,20,11],e:[.25,-.2,1],d:.7,p:.12});
const up=Q({h:[0,96.3],t:86,c:-9,n:4,d:.7,p:.2},sq);
const bear=Q({h:[33,51],t:8,c:-3,n:12,fr:[0,17,10,75],fl:[0,17,10,75],hr:[86,4,20],hl:[86,4,20],e:[-1,0,.5],g:[1,1],d:.75,p:.2});
const tip=Q({h:[36,90],t:-60,c:-16,n:-6,fr:[0,11,12,18],fl:[0,11,12,18],e:[-.3,.1,1],d:.8,p:.25},bear);
const lunge=Q({h:[-20,57],t:85,fl:[10,7,8,0],fr:[-61,17,10,74],hr:[30,117,15],hl:[-26,108,27],e:[-.6,-1,.35],d:.75,p:.12});
/* Rückenlage: Kopf bei -x, Bauch nach oben */
const lie=Q({h:[0,14],t:180,c:0,fr:[39,7,10,0],fl:[39,7,10,0],hr:[4,4,25],hl:[4,4,25],e:[0,.3,1],g:[1,1],d:1.1,p:.4});
const bug=Q({fr:[43,60,10,-75],fl:[43,60,10,-75],hr:[-50,71,17],hl:[-50,71,17],e:[.9,.4,.3],g:[0,0],d:1.2,p:.3},lie);
/* Vierfüßler auf den Knien */
const four=Q({h:[0,51],t:11,c:0,n:6,fr:[-42,8,10,150],fl:[-42,8,10,150],hr:[50,4,19],hl:[50,4,19],e:[-.8,-.5,.4],g:[1,1],d:1.2,p:.3});
const X=window.UEB={
cat:{az:62,k:[Q({c:-20,n:-26,d:1.7,p:.5},four),Q({c:14,n:22,d:1.7,p:.5},four)]},
tilt:{az:68,k:[Q({c:9,h:[0,15],d:1.5,p:.5},lie),Q({c:-9,h:[1,14],d:1.5,p:1.1},lie)]},
bridge:{az:66,k:[lie,Q({h:[-4,33],t:203,n:-20,p:.9},lie)]},
dead:{az:60,k:[bug,Q({fr:[86,24,10,-70],hl:[-104,24,19]},bug),bug,Q({fl:[86,24,10,-70],hr:[-104,24,19]},bug)]},
bird:{az:60,k:[four,Q({fr:[-88,55,9,92],hl:[106,66,19],g:[1,0],p:.9},four),four,Q({fl:[-88,55,9,92],hr:[106,66,19],g:[0,1],p:.9},four)]},
lunge:{az:38,sp:0.95,k:[lunge,Q({h:[8,96.3],t:92,c:-4,fr:[38,60,9,18],hr:[-20,104,28],hl:[26,130,10],d:.7,p:.22},lunge)]},
walk:{az:14,sp:1.42,k:[Q({d:.7,p:.25}),fold,w1,w2,Q({d:.35},plank),low,plank,Q({hr:[101,4,20],hl:[80,4,20]},w2),w1,Q({d:.35},fold)]},
dive:{az:58,sp:1.06,k:[dog,plank,low,plank]},
rdl:{az:33,sp:1.19,k:[Q({d:.85,p:.12}),Q({fr:[-89,82,8,86]},bent),Q({d:.85,p:.12}),Q({fl:[-89,82,8,86]},bent)]},
squat:{az:27,rel:1,k:[sq,Q({fr:[36,64,10,14],w:26},up),sq,Q({fl:[36,64,10,14],w:-26},up)]},
bear:{az:42,sp:1.05,k:[bear,Q({hr:[10,15,-9],g:[0,1],w:-12},tip),bear,Q({hl:[10,15,-9],g:[1,0],w:12},tip)]},
march:{az:32,k:[Q({fr:[36,60,10,14],hl:[26,118,20],hr:[-22,96,26],d:.38}),Q({d:.38,p:0}),Q({fl:[36,60,10,14],hr:[26,118,20],hl:[-22,96,26],d:.38}),Q({d:.38,p:0})]},
roll:{az:36,k:[Q({hr:[6,203,20],hl:[6,203,20],e:[.4,0,1],d:1,p:.6}),Q({h:[-7,96],t:20,c:-10,hr:[92,150,20],hl:[92,150,20],e:[0,-.4,1],d:1,p:0}),Q({d:1,p:.7},fold),Q({h:[-7,96],t:20,c:-10,hr:[92,150,20],hl:[92,150,20],e:[0,-.4,1],d:1,p:0})]},
hip:{az:50,k:[Q({h:[-20,53],fl:[16,7,9,0],fr:[-66,9,10,88],hr:[12,72,14],hl:[14,66,10],d:1.6,p:1}),Q({h:[-10,49],t:93,fl:[16,7,9,0],fr:[-66,9,10,88],hr:[14,70,14],hl:[16,64,10],d:1.6,p:1.6})]},
stretch:{az:58,k:[Q({fr:[0,8,9,4],d:1.2,p:.7},dog),Q({fl:[0,8,9,4],d:1.2,p:.7},dog)]}};

const mix=(a,b,t)=>typeof a=='number'?a+(b-a)*t:a.map((v,i)=>v+(b[i]-v)*t);
const still=matchMedia('(prefers-reduced-motion:reduce)');
/* Weiche Bewegung: an Haltepunkten Ruhe, dazwischen ohne Stocken durchlaufen */
const her=(a,b,va,vb,u,d)=>{const s=u*u,c=s*u;return a*(2*c-3*s+1)+b*(3*s-2*c)+va*d*(c-2*s+u)+vb*d*(c-s)};
function at(ex,time){const k=ex.k,L=k.length;let t=time%k.reduce((s,p)=>s+p.d+p.p,0);
 for(let i=0;i<L;i++){const p=k[i],q=k[(i+1)%L];if(t<p.p)return p;t-=p.p;
  if(t<q.d){if(still.matches)return p;const u=t/q.d,s=u*u*(3-2*u),o=k[(i+L-1)%L],r=k[(i+2)%L],O={};
   const f=(a,b,x,y)=>her(a,b,p.p?0:(b-x)/(p.d+q.d),q.p?0:(y-a)/(q.d+r.d),u,q.d);
   for(const n in S0){const A=p[n],B=q[n];if(n=='g'||n=='e'||n[0]=='f')O[n]=mix(A,B,s);
    else if(n[0]=='h'&&n.length>1){O[n]=mix(A,B,s);const j=n=='hr'?0:1;if(p.g[j]&&q.g[j]&&!ex.rel)O[n][1]+=Math.sin(Math.PI*u)*Math.min(7,Math.abs(A[0]-B[0])*.3)}
    else O[n]=typeof A=='number'?f(A,B,o[n],r[n]):A.map((v,c)=>f(v,B[c],o[n][c],r[n][c]))}return O}t-=q.d}return k[0]}
function ik(o,e,l1,l2,pole){let v=sub(e,o),d=Math.hypot(...v);const y=nrm(v);d=Math.min(d,l1+l2-.15);const a=(l1*l1-l2*l2+d*d)/(2*d),h=Math.sqrt(Math.max(0,l1*l1-a*a));
 const p=nrm(add(pole,y,-dot(pole,y)));return[add(add(o,y,a),p,h),add(o,y,d),p]}
function bones(ex,p){const J=[],ax=(a,w=0)=>{const c=Math.cos(rad(a)),s=Math.sin(rad(a)),x=[s,-c,0],y=[c,s,0],z=[0,0,1],cw=Math.cos(rad(w)),sw=Math.sin(rad(w));return[add(x.map(v=>v*cw),z,-sw),y,add(z.map(v=>v*cw),x,sw)]};
 const Rp=ax(p.t-p.c,p.w*.2),Rc=ax(p.t+p.c*.8,p.w),h=[...p.h,0],m=add(h,Rp[1],21),s=add(m,Rc[1],29.5);
 J[0]=[h,Rp];J[1]=[m,Rc];J[2]=[add(m,Rc[1],38.5),ax(p.t+p.c+p.n,p.w*.35)];
 [1,-1].forEach((q,i)=>{const b=3+i*6,f=q>0?p.fr:p.fl,hd=q>0?p.hr:p.hl,g=p.g[i];
  const S=add(s,Rc[2],18.5*q),T=ex.rel?to(s,Rc,[hd[0],hd[1],hd[2]*q]):[hd[0],hd[1],hd[2]*q];
  let e=[p.e[0],p.e[1],p.e[2]*q];if(ex.rel)e=to([0,0,0],Rc,e);
  const[E,W,pe]=ik(S,T,A1,A2,e),fw=pe.map(v=>-v);
  J[b]=[S,fr(sub(S,E),fw)];J[b+1]=[E,fr(sub(E,W),fw)];
  const F=J[b+1][1];let dir=F[1].map(v=>-v),th=F[0];
  if(ex.rel){dir=nrm(add(dir,Rc[1],.3))}
  J[b+2]=[W,fr(mix(dir,[1,0,.12*q],g).map(v=>-v),mix(th,[0,0,-q],g))];
  const H=to(h,Rp,[0,0,9.5*q]),A=[f[0],f[1],f[2]*q],v=sub(A,H),[K,A_]=ik(H,A,L1,L2,[-v[1],v[0],Math.abs(v[1])*.16*q]),kf=[-v[1],v[0],Math.abs(v[1])*.16*q];
  J[b+3]=[H,fr(sub(H,K),kf)];J[b+4]=[K,fr(sub(K,A_),kf)];
  const a=rad(-f[3]),tz=.14*q;J[b+5]=[A_,fr([-Math.sin(a),Math.cos(a),0],[Math.cos(a),Math.sin(a),tz])]});
 return J}
function mats(J,mir,out){for(let i=0;i<15;i++){const[o,R]=J[i],[r,Q]=rest[i],M=[];
  for(let c=0;c<3;c++)for(let k=0;k<3;k++)M[c*3+k]=R[0][k]*Q[0][c]+R[1][k]*Q[1][c]+R[2][k]*Q[2][c];
  const t=[0,1,2].map(k=>o[k]-(M[k]*r[0]+M[3+k]*r[1]+M[6+k]*r[2]));
  out.set([M[0],M[1],M[2]*mir,0,M[3],M[4],M[5]*mir,0,M[6],M[7],M[8]*mir,0,t[0],t[1],t[2]*mir,1],i*16)}}

/* Kamera so wählen, dass die ganze Bewegung ins Feld passt */
const FOV=rad(24);
function cam(ex,asp,pad){const key='c'+(pad||0)+asp.toFixed(2);if(ex[key])return ex[key];const a=rad(ex.az),e=rad(9),b=[Math.cos(a)*Math.cos(e),Math.sin(e),Math.sin(a)*Math.cos(e)],r=nrm(cross([0,1,0],b)),u=cross(b,r);
 const pts=[],T=ex.k.reduce((s,p)=>s+p.d+p.p,0);
 for(let i=0;i<24;i++){const J=bones(ex,at(ex,T*i/24));J.forEach(([o,R],n)=>{pts.push([o,n==2?0:10]);if(n==2)pts.push([add(o,R[1],15),12]);if(n==5||n==11)pts.push([add(o,R[1],-12),6]);if(n==8||n==14)pts.push([add(o,R[0],14),6])})}
 let c=[20,70,0],D=600;const ty=Math.tan(FOV/2),tx=ty*asp;
 for(let n=0;n<12;n++){let x0=9,x1=-9,y0=9,y1=-9;for(const[p,m]of pts){const v=sub(p,c),z=D-dot(v,b),x=dot(v,r)/z,y=dot(v,u)/z,k=m/z;x0=Math.min(x0,x-k);x1=Math.max(x1,x+k);y0=Math.min(y0,y-k);y1=Math.max(y1,y+k)}
  c=add(add(c,r,(x0+x1)/2*D),u,(y0+y1)/2*D);D*=Math.max((x1-x0)/2/tx/.93,(y1-y0)/2/ty/(pad?.68:.86))}
 c=add(c,u,ty*D*(pad?-.01:.05));
 const P=add(c,b,D),n=60,f=2400,A=(f+n)/(n-f),Bz=2*f*n/(n-f),sx=1/tx,sy=1/ty,d=[-dot(r,P),-dot(u,P),-dot(b,P)];
 return ex[key]={V:[r[0],u[0],b[0],0,r[1],u[1],b[1],0,r[2],u[2],b[2],0,...d,1],P:[sx,0,0,0,0,sy,0,0,0,0,A,-1,0,0,Bz,0],D}}

/* Arbeitende Muskeln je Übung, Nummern wie in body.js */
const MU={lunge:[7,6,2],walk:[1,3,4,2],dive:[1,3,4],rdl:[8,6,5],squat:[7,6,2],bear:[3,2,7],march:[7,2],roll:[8,5],hip:[7,6],cat:[5,2],tilt:[2,6],bridge:[6,8,2],dead:[2],bird:[6,5,2],stretch:[8,9,5]};
window.MUSKEL=['','Brust','Rumpf','Schultern','Trizeps','Rücken','Gesäß','Oberschenkel vorn','Oberschenkel hinten','Waden'];window.UEBMUSKEL=MU;
const SK=`#version 300 es
precision highp float;layout(location=0)in vec3 p;layout(location=1)in vec3 n;layout(location=2)in float c;layout(location=3)in vec4 bi;layout(location=4)in vec4 bw;layout(location=5)in vec2 gi;layout(location=6)in vec2 gw;
uniform mat4 V,P,B[15];uniform float G[11];out vec3 N,R,E,W;out float C,K;
void main(){vec3 q=p*.01;mat4 M=B[int(bi.x)]*bw.x+B[int(bi.y)]*bw.y+B[int(bi.z)]*bw.z+B[int(bi.w)]*bw.w;vec4 w=M*vec4(q,1.);w/=w.w;w.y=max(w.y,.3);
W=w.xyz;N=mat3(V)*(mat3(M)*n);R=q;C=c;K=G[int(gi.x)]*gw.x+G[int(gi.y)]*gw.y;vec4 e=V*w;E=e.xyz;gl_Position=P*e;}`;
const SF=`#version 300 es
precision highp float;in vec3 N,R,E,W;in float C,K;uniform mat4 V;out vec4 o;
void main(){vec3 n=normalize(N),v=normalize(-E),l=normalize(vec3(-.55,.7,.6)),r=normalize(vec3(.8,.35,-.55)),up=normalize(mat3(V)*vec3(0,1,0));
float top=102.5-abs(R.x)*.1,y=R.y-(80.+abs(R.z)*.3),aa=fwidth(R.y)+.02,s=step(abs(R.z),24.)*smoothstep(-aa,aa,top-R.y)*smoothstep(-aa,aa,y),band=s*smoothstep(-aa,aa,R.y-top+2.6);
float k=smoothstep(.35,.75,K)*(1.-s);
vec3 al=mix(vec3(.74,.77,.76),vec3(.07,.80,.68),k*.95);al=mix(al,vec3(.02,.075,.066),s);al=mix(al,vec3(.07,.80,.68),band*.85);
float d=max(dot(n,l)*.72+.28,0.),h=dot(n,up)*.5+.5,f=pow(1.-max(dot(n,v),0.),3.),ao=(1.-.62*smoothstep(.04,.8,C)*(1.-s*.6))*mix(.72,1.,smoothstep(0.,28.,W.y+(1.-h)*10.));
vec3 c=al*(vec3(1.,.975,.94)*d*d*1.02+mix(vec3(.06,.09,.085),vec3(.25,.31,.30),h))*ao;
c+=vec3(1.,.98,.95)*pow(max(dot(n,normalize(l+v)),0.),34.)*.13*ao;c+=vec3(.25,.95,.84)*max(dot(n,r)+.25,0.)*f*.75;
c=c/(1.+max(max(c.r,max(c.g,c.b))-.82,0.)*.8);
o=vec4(pow(c,vec3(1./1.55)),1.);}`;
const RV=`#version 300 es
precision highp float;uniform mat4 V,P;out vec3 W;const vec2 q[6]=vec2[](vec2(0,0),vec2(1,0),vec2(1,1),vec2(0,0),vec2(1,1),vec2(0,1));
void main(){vec2 u=q[gl_VertexID];W=vec3(u.x*1000.-480.,0.,u.y*1000.-500.);gl_Position=P*V*vec4(W,1.);}`;
/* Weicher Bodenschatten aus den Gliedmaßen */
const RF=`#version 300 es
precision highp float;in vec3 W;uniform vec4 J[28];out vec4 o;
void main(){float a=1.;for(int i=0;i<14;i++){vec3 p=J[i*2].xyz,q=J[i*2+1].xyz;vec2 d=q.xz-p.xz;float t=clamp(dot(W.xz-p.xz,d)/max(dot(d,d),.01),0.,1.);vec3 c=mix(p,q,t);float r=J[i*2].w,h=max(c.y-r*.5,0.),s=r*1.1+h*.42;vec2 e=W.xz-c.xz+vec2(-.12,.1)*h;a*=1.-.62*exp(-dot(e,e)/(s*s))*r*1.3/(r*1.3+h*.55);}
float g=length(W.xz-vec2(30.,0.))/330.;vec3 b=mix(vec3(.094,.235,.208),vec3(.039,.090,.082),smoothstep(0.,.85,g));o=vec4(b*mix(vec3(.12),vec3(1.),a),1.);}`;

window.Figur=function(cv){const g=cv.getContext('webgl2',{antialias:true,alpha:false,powerPreference:'high-performance'});if(!g||!window.BODY)return null;
 const pr=(v,f)=>{const p=g.createProgram();for(const[t,s]of[[g.VERTEX_SHADER,v],[g.FRAGMENT_SHADER,f]]){const o=g.createShader(t);g.shaderSource(o,s);g.compileShader(o);if(!g.getShaderParameter(o,g.COMPILE_STATUS))throw Error(g.getShaderInfoLog(o));g.attachShader(p,o)}g.linkProgram(p);const U=n=>g.getUniformLocation(p,n);return{p,V:U('V'),P:U('P'),B:U('B'),G:U('G'),J:U('J')}};
 let sk,rm,va,ve;const nv=BODY.nv,nf=BODY.nf,raw=Uint8Array.from(atob(BODY.d),c=>c.charCodeAt(0)),mt=new Float32Array(240),sh=new Float32Array(112);
 function init(){sk=pr(SK,SF);rm=pr(RV,RF);ve=g.createVertexArray();va=g.createVertexArray();g.bindVertexArray(va);const b=(t,d)=>{g.bindBuffer(t,g.createBuffer());g.bufferData(t,d,g.STATIC_DRAW)};
  b(g.ARRAY_BUFFER,raw.slice(0,nv*6));g.enableVertexAttribArray(0);g.vertexAttribPointer(0,3,g.SHORT,false,6,0);
  b(g.ELEMENT_ARRAY_BUFFER,raw.slice(nv*6,nv*6+nf*6));b(g.ARRAY_BUFFER,raw.slice(nv*6+nf*6));
  [[1,3,g.BYTE,true,0],[2,1,g.UNSIGNED_BYTE,true,3],[3,4,g.UNSIGNED_BYTE,false,4],[4,4,g.UNSIGNED_BYTE,true,8],[5,2,g.UNSIGNED_BYTE,false,12],[6,2,g.UNSIGNED_BYTE,true,14]].forEach(([i,n,t,z,o])=>{g.enableVertexAttribArray(i);g.vertexAttribPointer(i,n,t,z,16,o)})}
 cv.addEventListener('webglcontextlost',e=>e.preventDefault());cv.addEventListener('webglcontextrestored',init);init();
 function shade(J,m){const S=[],a=(p,q,r)=>S.push(p[0],p[1],p[2]*m,r,q[0],q[1],q[2]*m,0),o=i=>J[i][0];a(o(0),o(1),14);a(o(1),o(2),15);a(o(2),add(o(2),J[2][1][1],16),9);
  for(const b of[3,9]){a(o(b),o(b+1),5);a(o(b+1),o(b+2),4);if(b==3)a(o(5),add(o(5),J[5][1][1],-14),4);else a(o(11),add(o(11),J[11][1][1],-14),4);a(o(b+3),o(b+4),8);a(o(b+4),o(b+5),5)}
  a(o(8),add(o(8),J[8][1][0],14),5);sh.set(S.slice(0,112))}
 /* cells: [{k,x,y,w,h,t,m}] in Pixeln, y von oben */
 return function(w,h,cells){if(g.isContextLost())return;if(cv.width!=w||cv.height!=h){cv.width=w;cv.height=h}g.enable(g.SCISSOR_TEST);
  for(const c of cells){const ex=X[c.k],y=h-c.y-c.h,K=cam(ex,c.w/c.h,c.pad),m=c.m||1,J=bones(ex,at(ex,c.t*(ex.sp||1)));g.viewport(c.x,y,c.w,c.h);g.scissor(c.x,y,c.w,c.h);g.clearColor(.039,.090,.082,1);g.clear(g.COLOR_BUFFER_BIT|g.DEPTH_BUFFER_BIT);
   g.disable(g.DEPTH_TEST);g.useProgram(rm.p);shade(J,m);g.uniform4fv(rm.J,sh);g.uniformMatrix4fv(rm.V,false,K.V);g.uniformMatrix4fv(rm.P,false,K.P);g.bindVertexArray(ve);g.drawArrays(g.TRIANGLES,0,6);
   g.enable(g.DEPTH_TEST);mats(J,m,mt);g.useProgram(sk.p);g.uniformMatrix4fv(sk.V,false,K.V);g.uniformMatrix4fv(sk.P,false,K.P);g.uniformMatrix4fv(sk.B,false,mt);
   const G=new Float32Array(11);MU[c.k].forEach(i=>G[i]=1);g.uniform1fv(sk.G,G);g.bindVertexArray(va);g.drawElements(g.TRIANGLES,nf*3,g.UNSIGNED_SHORT,0)}}};
}
