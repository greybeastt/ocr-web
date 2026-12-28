'use strict';
const $ = id => document.getElementById(id);
const esc = v => String(v ?? '').replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;').replaceAll('"','&quot;');
const label = v => esc(v).replaceAll('_',' ');
const onboarding='/seller/onboarding', app='/seller/application', contract='/seller/contract', queue='/operator/reviews';
const stages = ['Account','Offering','Seller type','Shop','Personal details','Branches','ID images','Application review','Agreement','Active'];
const states = ['account','offering','seller_type','shop_details','personal_details','branches','documents','completed'];
let role='seller', busy=false, actions=[], terms, privacy;
const sessions = {seller:null, operator:null};
const value = id => $(id).value.trim();
const input = (id,title,v='',type='text',attrs='') => `<label>${title}<input id="${id}" type="${type}" value="${esc(v)}" ${attrs}></label>`;
const select = (id,title,options,v) => `<label>${title}<select id="${id}">${options.map(o=>{
  const key=o.code??o.id??o;
  return `<option value="${esc(key)}" ${key===v?'selected':''}>${esc(o.label??o.name??o)}</option>`;
}).join('')}</select></label>`;
const check = (id,title) => `<label><input type="checkbox" id="${id}">${title}</label>`;
const group = (...buttons) => `<div class="actions">${buttons.join('')}</div>`;
const btn = (title,fn,secondary=false) => `<button data-act="${actions.push(fn)-1}" class="${secondary?'secondary':''}">${esc(title)}</button>`;
const json = data => `<pre>${esc(JSON.stringify(data,null,2))}</pre>`;
const box = html => `<div class="box">${html}</div>`;
const date = time => time ? new Date(time).toLocaleString() : '';
function screen(step,title,html){
  const list=role==='seller'?stages:['Operator access','Review queue','Decision'];
  $('steps').innerHTML=list.map((s,i)=>`<li class="${i===step?'current':i<step?'done':''}">${s}</li>`).join('');
  $('stage').textContent=`${role.toUpperCase()}   /   ${step+1} OF ${list.length}`;
  $('heading').textContent=title;
  $('view').innerHTML=html;
  $('identity').textContent=sessions[role]?.name||'';
  $('logout').hidden=!sessions[role];
  for(const r of Object.keys(sessions)) $(r).setAttribute('aria-pressed',role===r);
}
async function run(fn){
  if(busy)return;
  busy=true;
  $('error').textContent='';
  document.querySelector('main').inert=true;
  try {await fn();}
  catch(e){$('error').textContent=e.message;}
  finally {busy=false;document.querySelector('main').inert=false;}
}
$('view').onclick=e=>{
  const id=e.target.dataset.act;
  if(id!==undefined)run(actions[id]);
};
for(const r of Object.keys(sessions)) $(r).onclick=()=>run(()=>{role=r;return resume()});
$('refresh').onclick=()=>run(resume);
$('logout').onclick=()=>run(()=>{sessions[role]=null;$('history').replaceChildren();$('last').textContent='';return resume()});

async function api(path,method='GET',body,tag,key){
  const headers={}, auth=path.startsWith('/auth/');
  if(!auth && sessions[role]) headers.Authorization='Bearer '+sessions[role].token;
  if(tag)headers['If-Match']=tag;
  if(key)headers['Idempotency-Key']=key;
  const upload=body instanceof FormData;
  if(body&&!upload)headers['Content-Type']='application/json';
  const r=await fetch('/v1'+path,{method,headers,body:upload?body:JSON.stringify(body)});
  const data=r.status===204?null:r.headers.get('content-type')?.includes('json')?await r.json():await r.blob();
  const line=`${r.status} ${method} /v1${path}`;
  $('last').textContent=line;
  const entry=document.createElement('details');
  entry.innerHTML=`<summary>${esc(line)}</summary>`+json({
    request:auth?'Credentials hidden':upload?'Multipart file':body,
    response:auth&&r.ok?'Session data hidden':data instanceof Blob?data.type:data
  });
  $('history').prepend(entry);
  if($('history').children.length>40)$('history').lastChild.remove();
  if(!r.ok){
    if(r.status===401&&!auth){sessions[role]=null;await resume()}
    throw Error([data.detail||data.title||line,...(Array.isArray(data.errors)?data.errors.map(x=>x.field+' · '+x.message):[])].join('\n'));
  }
  return {data,tag:r.headers.get('etag')};
}
const get=async path=>(await api(path)).data;
const options=async key=>(await get('/catalog/options?group='+key)).data;
async function save(path,body,method='PUT',tag,key){
  await api(path,method,body,tag,key);
  await resume();
}
function commit(path,body,tag){
  const key=crypto.randomUUID();
  return ()=>save(path,body?.(),'POST',tag,key);
}
function upload(path,id,file=$(id).files[0]){
  if(!file)throw Error('Choose a file first.');
  const form=new FormData();
  form.append('file',file);
  return save(path,form);
}
async function download(path,name){
  const file=await get(path), a=document.createElement('a');
  a.href=URL.createObjectURL(file);
  a.download=name+'.'+(file.type.split('/')[1]||'bin');
  a.click();
  setTimeout(()=>URL.revokeObjectURL(a.href),30000);
}
async function legal(){
  [terms,privacy]=await Promise.all(['seller_terms','privacy_policy'].map(t=>get('/legal-documents/'+t)));
  return `<details><summary>Read draft terms and privacy policy</summary>${[terms,privacy].map(d=>`<p>${esc(d.contentMarkdown)}</p>`).join('')}</details>`+
    check('agree','I accept the draft seller terms and acknowledge the privacy policy.');
}
function consent(){
  if(!$('agree').checked)throw Error('Review the draft terms and privacy policy first.');
  return {acceptedTermsVersion:terms.version,acknowledgedPrivacyVersion:privacy.version};
}
async function login(path,body){
  const result=(await api('/auth/'+path,'POST',body)).data;
  sessions[role]={token:result.tokens?.accessToken??result.accessToken,name:result.seller?.email||result.seller?.phone||'Local Operator'};
  await resume();
}
function account(){
  const email=action=>()=>login('password/'+action,{email:value('email'),password:$('password').value});
  screen(0,'Seller account',`<p>Create a test seller or sign in to resume a saved application.</p>`+
    input('email','Email',`seller-${Date.now()}@example.com`,'email')+
    input('password','Password','','password','placeholder="At least 8 characters"')+
    group(btn('Create account',email('sign-up')),btn('Sign in',email('sign-in'),true),btn('Use phone',phone,true)));
}
async function phone(){
  const send=purpose=>async()=>{
    const {data}=await api('/auth/otp/challenges','POST',{purpose,phone:value('phone'),...(purpose==='sign_up'?consent():{})});
    screen(0,'Verify phone',input('code','Local demo code','1234')+
      group(btn('Verify',()=>login('otp/challenges/'+data.id+'/verify',{code:value('code')})),btn('Back',phone,true)));
  };
  screen(0,'Phone access',input('phone','Egyptian mobile number','+2010')+await legal()+
    group(btn('Register',send('sign_up')),btn('Sign in',send('sign_in'),true),btn('Use email',account,true)));
}
async function resume(){
  actions=[];
  if(role==='operator')return operator();
  if(!sessions.seller)return account();
  const draft=await get(onboarding);
  const step=states.indexOf(draft.currentStep);
  if(step<6)return registration(step,draft);
  return application(await api(app));
}
async function registration(step,d){
  const put=(field,body)=>save(onboarding+'/'+field,body);
  if(step===1)return screen(step,'What do you offer?',select('offering','Offering',[
    {code:'both',label:'Products and education'},{code:'market',label:'Products'},{code:'educational_services',label:'Education'}])+
    group(btn('Continue',()=>put('offering',{offering:value('offering')}))));
  const types=(await get('/catalog/seller-types?offering='+d.offering)).data;
  if(step===2)return screen(step,'Choose a seller type',select('type','Seller type',types,'educator')+
    group(btn('Continue',()=>put('seller-type',{sellerType:value('type')}))));
  const type=types.find(t=>t.code===d.sellerType);
  if(step===3){
    const kind=type.shopDetailsKind;
    const fields={market:{sectors:'market_sectors'},education:{formats:'teaching_formats',subjects:'teaching_subjects'},workshop:{services:'workshop_services',fields:'workshop_fields'}}[kind];
    let form=input('shop','Shop name','Studio Olive');
    for(const [id,key] of Object.entries(fields))form+=select(id,label(key),await options(key));
    return screen(step,type.label,form+group(btn('Save shop',()=>put('shop-details',{
      name:value('shop'),kind,...Object.fromEntries(Object.keys(fields).map(k=>[k,[value(k)]]))
    }))));
  }
  if(step===4){
    const gov=(await get('/locations/governorates?countryCode=EG')).data;
    const form=input('first','First name','Sara')+input('last','Last name','Demo')+
      select('gov','Governorate · Egypt',gov,'gov_cairo')+select('job','Job title',await options('job_titles'))+
      input('count','Number of branches · 0 for online only',0,'number','min="0"')+
      (type.requiredEvidence.length?input('tax','Tax card number','123456789')+input('register','Commercial register','12345'):'')+
      await legal();
    return screen(step,'Personal details',form+group(btn('Save details',()=>put('personal-details',{
      firstName:value('first'),lastName:value('last'),countryCode:'EG',governorateId:value('gov'),jobTitle:value('job'),
      branchCount:Number(value('count')),authorisedBrands:[],...consent(),
      ...($('tax')?{taxCardNumber:value('tax'),commercialRegisterNumber:value('register')}:{})
    }))));
  }
  const governorateId=d.personalDetails.governorateId;
  const cities=(await get('/locations/cities?governorateId='+governorateId)).data;
  const filled=d.branches.filter(b=>b.branch).length;
  screen(5,'Branches',`<p>${filled} of ${d.branches.length} saved. One complete branch is enough.</p>`+
    select('slot','Branch slot',d.branches.map(b=>({id:b.slot,name:b.slot+' · '+(b.branch?.name||'Empty')})),d.branches.find(b=>!b.branch)?.slot)+
    input('branch','Branch name','Demo branch')+select('city','City',cities,'city_zamalek')+
    input('address','Address','12 Test Street')+input('lat','Latitude','30.0609')+input('lon','Longitude','31.2197')+
    group(btn('Save branch',()=>put('branches/'+value('slot'),{name:value('branch'),governorateId,cityId:value('city'),
      addressDetails:value('address'),location:{latitude:Number(value('lat')),longitude:Number(value('lon'))}})),
      filled?btn('Confirm branches',()=>save(onboarding+'/branches/confirm',undefined,'POST'),true):''));
}

function sample(side){
  const canvas=document.createElement('canvas');
  canvas.width=500;canvas.height=300;
  const ctx=canvas.getContext('2d');
  ctx.fillStyle='#eeeaf9';ctx.fillRect(0,0,500,300);ctx.fillStyle='#523393';
  ctx.font='bold 28px sans-serif';ctx.fillText('SAMPLE ONLY',32,90);
  ctx.fillText(side.toUpperCase()+' / '+Date.now(),32,200);
  return new Promise(resolve=>canvas.toBlob(blob=>resolve(new File([blob],side+'.png',{type:'image/png'}))));
}
function application({data:d,tag}){
  if(d.status==='approved')return agreement();
  const draft=d.status==='draft', fixes=d.corrections||[];
  let html=d.reason?`<p>${esc(d.reason)}</p>`:'';
  if(d.targetAt)html+=`<p>Expected by ${date(d.targetAt)}</p>`;
  if(d.status==='under_review')html+='<p>Switch to Operator to review this application. Return to Seller to see the decision.</p>';
  for(const side of ['front','back']){
    const fix=fixes.find(f=>f.target===side);
    if(!draft&&!fix)continue;
    const path=app+'/id-images/'+side, saved=d.presentSides.includes(side);
    html+=box(`<b>${side==='front'?'Front':'Back'} · ${fix?.addressed?'Updated':saved?'Saved':'Missing'}</b>`+
      (fix?`<p>${esc(fix.reason)}</p>`:'')+
      input(side,'JPEG or PNG · up to 5 MiB','','file','accept="image/jpeg,image/png"')+
      group(btn('Upload '+side,()=>upload(path,side)),btn('Use sample '+side,async()=>upload(path,side,await sample(side)),true),
        saved?btn('Download',()=>download(path,side),true):''));
  }
  const reg=fixes.find(f=>f.target==='commercialRegisterNumber');
  if(reg)html+=box(esc(reg.reason)+input('number','Commercial register'+(reg.addressed?' · Updated':''))+
    btn('Save correction',()=>save(app,{commercialRegisterNumber:value('number')},'PATCH',tag)));
  if(['confirm','resubmit'].includes(d.nextAction))
    html+=group(btn(draft?'Submit application':'Resubmit application',commit(app+'/submissions',null,tag)));
  if(d.decidedAt)html+=`<p>Decision on ${date(d.decidedAt)}</p>`;
  if(d.canRequestReview)html+=`<p>Request a second review before ${date(d.reviewRequestUntil)}.</p>`+
    btn('Request second review',commit(app+'/review-requests',null,tag));
  screen(draft?6:7,({draft:'ID images',under_review:'Under review',fixes_needed:'Corrections requested',rejected:'Application rejected'})[d.status],html);
}
async function agreement(){
  const {data:c,tag}=await api(contract);
  const home=await get('/seller/home');
  let html=`<p>Application approved · ${label(c.status)}</p>`;
  if(!c.consentCurrent){
    html+=await legal()+btn('Renew consent',async()=>{
      consent();
      await api('/seller/consents/seller_terms','PUT',{version:terms.version,action:'accept'});
      await save('/seller/consents/privacy_policy',{version:privacy.version,action:'acknowledge'});
    });
  }
  html+=box(btn('Download blank PDF',()=>download(contract+'/document','agreement'),true));
  if(c.receipt)html+=box('<b>Signing receipt</b>'+json(c.receipt));
  if(c.returnReason)html+=box('Returned · '+esc(c.returnReason)+(c.affectedPage?' · Page '+c.affectedPage:''));
  const paper=contract+'/paper-copy';
  if(c.status==='pending_check')html+=box('Switch to Operator to check the signed copy. Target time '+date(c.targetAt));
  if(c.consentCurrent&&['ready','copy_rejected','copy_attached'].includes(c.status)){
    html+=box('<b>Sign on paper</b><p>'+esc(c.instructions)+'</p>'+
      input('copy','Signed PDF, JPEG or PNG · up to 10 MB','','file','accept="application/pdf,image/jpeg,image/png"')+
      btn(c.copy?'Replace copy':'Upload copy',()=>upload(paper,'copy')));
    if(c.status==='copy_attached'){
      html+=box(esc(c.copy.filename)+check('signed','I signed this copy')+
        group(btn('Send for review',commit(contract+'/signature-checks',()=>({
          agreementVersion:c.agreementVersion,copyId:c.copy.copyId,signedConfirmed:$('signed').checked
        }),tag)),btn('Remove copy',()=>save(paper,undefined,'DELETE'),true)));
    }else{
      html+=box(`<details><summary>Sign in the app instead</summary><p>${esc(c.agreement)}</p><p>${esc(c.refundAnnex)}</p><p>${esc(c.offersAnnex)}</p>`+
        input('signer','Full name')+check('agreed','I agree to the draft and both annexes')+
        btn('Sign draft',commit(contract+'/signatures',()=>({agreementVersion:c.agreementVersion,refundVersion:c.refundVersion,
          offersVersion:c.offersVersion,fullName:value('signer'),agreed:$('agreed').checked}),tag))+'</details>');
    }
  }
  html+=box('<div id="preference">'+btn('Optional discount',showDiscount,true)+'</div>');
  screen(home.active?9:8,home.active?'Account active':'Seller agreement',html);
}
async function showDiscount(){
  const path='/seller/discount-selection';
  const {discountOptions,discount}=await get(path);
  const current=discount?label(discount.optionCode)+(discount.percentage==null?'':' · '+discount.percentage+'%'):'None';
  $('preference').innerHTML='<b>Optional discount</b><p>Saved choice · '+current+'. Changing this leaves your agreement unchanged.</p>'+
    select('discount','Plan',discountOptions,discount?.optionCode)+input('rate','Percentage',discount?.percentage??10,'number')+
    btn('Save preference',async()=>{
      const optionCode=value('discount');
      await api(path,'PUT',{optionCode,percentage:optionCode==='combined'?null:Number(value('rate'))});
      await showDiscount();
    });
  $('discount').onchange=()=>{$('rate').parentNode.hidden=value('discount')==='combined'};
  $('discount').onchange();
}
async function operator(cursor){
  if(!sessions.operator){
    return screen(0,'Operator sign-in','<p>Use your local Operator password. The seller session stays open in this tab.</p>'+
      input('staff','Operator password','','password')+
      group(btn('Sign in to review',()=>login('operator',{password:value('staff')})))+
      '<p>For this demo, copy the password from <code>~/.config/custiva/local-operator.txt</code>.</p>');
  }
  const page=await get(queue+(cursor?'?cursor='+cursor:''));
  let html=page.data.length?'':'<p>No cases waiting. Submit a seller application or signed copy first.</p>';
  for(const item of page.data){
    html+=box(`<b>${item.kind==='application'?'Seller application':'Paper signature'}</b>
      <p>${date(item.queuedAt)} · ${esc(item.id)}</p>`+
      btn('Open case',()=>review(queue+'/'+item.id)));
  }
  if(page.nextCursor)html+=btn('More cases',()=>operator(page.nextCursor),true);
  screen(1,'Review queue',html);
}
async function review(path){
  const {data:d,tag}=await api(path);
  const paper=d.review.kind==='paper_signature';
  let html=`<p>${esc(d.registration.shopDetails.name)} · ${label(d.registration.sellerType)}</p>`+
    '<details><summary>Registration and history</summary>'+json(d)+'</details>'+
    group(...(paper?['paper_copy']:['front','back']).map(k=>btn('Download '+label(k),()=>download(path+'/evidence/'+k,k),true)));
  const choices=paper?['signed','copy_rejected']:['approved','fixes_needed','rejected'];
  const targets=['front','back','commercialRegisterNumber'];
  html+=select('outcome','Decision',choices)+input('reason','Reason visible to the seller');
  if(!paper)html+='<div hidden id="fixes">Choose what to correct'+targets.map(k=>check(k,k)).join('')+'</div>';
  const decide=commit(path+'/decisions',()=>{
    const outcome=value('outcome'),reason=value('reason');
    if(!reason)throw Error('Enter a reason for this decision.');
    const body={outcome,reason};
    if(outcome==='fixes_needed')body.corrections=targets.filter(k=>$(k).checked).map(target=>({target,reason}));
    return body;
  },tag);
  screen(2,paper?'Check paper signature':'Review application',html+group(btn('Submit decision',decide),btn('Queue',resume,true)));
  if(!paper)$('outcome').onchange=()=>{$('fixes').hidden=value('outcome')!=='fixes_needed'};
}
run(resume);
