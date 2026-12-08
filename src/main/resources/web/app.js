'use strict';
const $=id=>document.getElementById(id);
const token=location.hash.slice(1)||sessionStorage.getItem('editorToken')||'';
if(token){sessionStorage.setItem('editorToken',token);history.replaceState(null,'',location.pathname);}
let state={loaded:false,revision:0},current=0,tab='basic',pending=new Map(),editTarget=null,busy=false,lastExportRevision=-1,stopped=false;
const classes={initial:'初始角色記錄 (唯讀)',priest:'牧師',ranger:'遊俠',sorcerer:'術士',warrior:'戰士',wizard:'法師',paladin:'聖騎士',rogue:'盜賊',warlock:'咒術師'};
const specializations={divine_light:'聖光',crusader:'十字軍',flaggelant:'苦修',marksman:'神射',beasts:'野獸',nature:'自然',fire:'火焰',ice:'冰霜',lightning:'雷電',berserker:'狂戰',primalist:'原始',tyrant:'暴君',evocation:'塑能',conjuration:'召喚',transmutation:'變化',justice:'正義',divine:'神聖',radiance:'光輝',blades:'刀刃',poison:'毒素',demolitions:'爆破',summoning:'召喚',souls:'靈魂',chaos:'混沌'};
function classLabel(id){if(classes[id])return t(classes[id]);const [base,...parts]=(id||'').split('_');const name=classes[base];if(!name)return t('未知職業');const spec=specializations[parts.join('_')];return spec?`${t(name)} / ${t(spec)}`:t(name);}
const materials=['金錢','木材','石材','鐵','水晶','粉塵','礦石'];
const basicFields=[['name','角色名稱'],['level','等級'],['experience','經驗值'],['ngp','NG+ 等級'],['bonus-stats','額外屬性點來源 (非剩餘點數)'],['bonus-skills','額外技能點來源 (非剩餘點數)'],['rerolls-used','已用重骰次數'],['dash-charges','目前衝刺次數'],['potion-charges-used','已用藥水次數'],['shadow-curses','暗影詛咒']];
const attributes=[['str','力量'],['dex','敏捷'],['int','智力'],['foc','專注'],['vit','體質']];
const keyFor=(block,path)=>JSON.stringify([block,path]);
function section(){return state.sections?.find(s=>s.index===current);}
function fieldBy(path){return section()?.fields.find(f=>JSON.stringify(f.path)===JSON.stringify(path));}
function localValue(field,block=current){return pending.get(keyFor(block,field.path))?.value??field.value;}
function element(tag,cls,text){const e=document.createElement(tag);if(cls)e.className=cls;if(text!==undefined)e.textContent=text;return e;}
let featureDraft={};
let notice='',noticeSuccess=false;
function notify(message,success=false){notice=message;noticeSuccess=success;$('alert').textContent=message;$('alert').hidden=!message;$('alert').classList.toggle('toast-success',success);}
function dirty(){return pending.size>0||((state.changes||0)>0&&lastExportRevision!==state.revision);}
function setBusy(value){busy=value;for(const b of document.querySelectorAll('[data-feature-action]'))b.disabled=value||!state.checksumValid||section()?.readOnly; $('language-btn').disabled=value||stopped;$('scan-btn').disabled=value||stopped;$('open-btn').disabled=value;$('export-btn').disabled=value||!state.loaded||!state.checksumValid;$('apply-btn').disabled=value||pending.size===0;}
async function request(path,options={}){
  const headers={'X-Editor-Token':token,...options.headers};
  const response=await fetch(path,{...options,headers});
  if(!response.ok){let message=t('本機服務處理失敗.');try{message=I18N.error((await response.json()).error)||message;}catch{}throw new Error(message);}
  return response;
}
async function post(path,data){return (await request(path,{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(data)})).json();}
async function guarded(action){if(busy)return;setBusy(true);try{notify('');await action();}catch(e){notify(e.message||String(e));}finally{setBusy(false);}}
async function openFile(file){
  if(!file)return;
  if(file.size>32*1024*1024){notify(t('檔案超過 32 MB 支援範圍.'));return;}
  if(dirty()&&!confirm(t('目前有尚未匯出的修改. 載入另一份存檔並放棄這些修改?')))return;
  await guarded(async()=>{
    const response=await request('/api/open',{method:'POST',headers:{'Content-Type':'application/octet-stream','X-File-Name':encodeURIComponent(file.name)},body:file});
    acceptState(await response.json());
  });
}
function stage(field,value,block=current){
  const key=keyFor(block,field.path);
  if(value===field.value)pending.delete(key);else pending.set(key,{block,path:field.path,value});
  updateStatus();
}
function validate(field,value,nonnegative=false){
  if(field.kind==='INT32'||field.kind==='INT64'){
    const text=value.trim().replaceAll(',','');if(!/^[+-]?\d+$/.test(text))throw new Error(t('請輸入十進位整數.'));
    const n=BigInt(text),bits=field.kind==='INT32'?32n:64n;
    if(n<-(1n<<(bits-1n))||n>=(1n<<(bits-1n)))throw new Error(t('數值超出 {kind} 有號整數範圍.',{kind:field.kind}));
    if(nonnegative&&n<0n)throw new Error(t('基本數值不可為負數.'));
  }else if(field.kind.startsWith('FLOAT')){
    if(!value.trim()||!Number.isFinite(Number(value)))throw new Error(t('請輸入有限數值.'));
  }else if(field.kind==='BOOLEAN'&&!['true','false'].includes(value))throw new Error(t('請輸入 true 或 false.'));
  else if(field.kind==='STRING'&&(value.includes('\0')||new TextEncoder().encode(value).length>4096))throw new Error(t('字串太長或含有 NUL 字元.'));
}
async function applyPending(){
  if(!pending.size)return;
  const edits=[...pending.values()];
  for(const edit of edits){const s=state.sections.find(s=>s.index===edit.block);const f=s?.fields.find(f=>JSON.stringify(f.path)===JSON.stringify(edit.path));if(!f)throw new Error(t('找不到待修改欄位.'));validate(f,edit.value);}
  state=await post('/api/apply',{revision:state.revision,edits});pending.clear();render();
}
function render(){
  $('empty').hidden=state.loaded;$('workspace').hidden=!state.loaded;$('install-help').hidden=!state.loaded;
  if(!state.loaded){setBusy(busy);return;}
  $('filename').textContent=state.fileName;renderInstallHelp();
  $('file-meta').textContent=t('H2SV v{version} / {heroes} 個獨立角色 / {size} KB',{version:state.version,heroes:state.heroCount,size:(state.sourceBytes/1024).toFixed(1)});
  $('checksum').textContent=state.checksumValid?t('來源校驗通過'):t('校驗不符 / 僅供檢視');$('checksum').classList.toggle('bad',!state.checksumValid);
  renderNavigation();renderPanel();updateStatus();setBusy(busy);
}
function renderNavigation(){
  $('sections').replaceChildren();
  for(const s of state.sections){
    const b=element('button',s.index===current?'active':'');b.type='button';b.setAttribute('aria-current',s.index===current?'page':'false');
    b.append(element('span','nav-icon',s.index===0?'T':String(s.index-1).padStart(2,'0')));
    const text=element('span');text.append(element('span','nav-title',s.index===0?t('城鎮與資源'):classLabel(s.classId)),element('span','nav-subtitle',s.index===0?t('共用進度'):s.name||t('未命名')));
    b.append(text);b.addEventListener('click',()=>{current=s.index;renderNavigation();renderPanel();});$('sections').append(b);
  }
}
function renderPanel(){
  const s=section();if(!s)return;
  $('section-type').textContent=current===0?'TOWN & SHARED RESOURCES':'HERO PROFILE';
  $('section-title').textContent=current===0?t('城鎮與共用資源'):`${classLabel(s.classId)} / ${s.name||t('未命名')}`;
  $('section-detail').textContent=current===0?t('設定檔: {profile} / {detail}',{profile:state.profile||t('未儲存名稱'),detail:t(state.townPresent?t('共用進度資料已存在.'):t('此檔尚未建立城鎮資料.'))}):s.readOnly?t('ID 0 / 尚未儲存可辨識的職業與名稱, 此記錄僅供檢視.'):t('角色 ID: {id} / 修改只套用到此角色.',{id:s.id});
  renderBasic();renderAttributes();renderMastery();renderEquipment();renderChapel();renderTable();selectTab(tab);
}
function makeField(label,path){
  label=t(label);
  const f=fieldBy(path);if(!f||!['INT32','INT64','STRING','FLOAT32','FLOAT64'].includes(f.kind))return null;
  const wrap=element('label','field');wrap.append(element('span','field-label',label));
  const input=element('input');input.value=localValue(f);input.disabled=!state.checksumValid||!f.editable;
  input.setAttribute('aria-label',label);input.dataset.path=JSON.stringify(path);
  if(f.kind.startsWith('INT'))input.inputMode='numeric';input.autocomplete='off';input.spellcheck=false;
  input.classList.toggle('changed',f.changed||pending.has(keyFor(current,path)));
  input.addEventListener('input',()=>{stage(f,input.value);input.classList.toggle('changed',f.changed||pending.has(keyFor(current,path)));input.setCustomValidity('');});
  input.addEventListener('change',()=>{try{validate(f,input.value,f.kind!=='STRING');input.setCustomValidity('');}catch(e){input.setCustomValidity(e.message);input.reportValidity();}});
  wrap.append(input,element('div','field-meta',path.join(' / ')));return wrap;
}
function renderBasic(){
  const pane=$('basic');pane.replaceChildren();
  if(!state.checksumValid)pane.append(element('div','readonly-note',t('來源校驗碼不符. 可以檢視內容, 不開放修改與匯出.')));
  const grid=element('div','fields-grid');
  if(current===0){
    if(!state.townPresent){pane.append(element('p','section-note',t('這份初始存檔尚未建立城鎮資料, 因此沒有可編輯的城鎮資源. 左側初始角色記錄可供唯讀檢查.')));return;}
    pane.append(element('p','section-note',t('城鎮資源與角色資料分開儲存. 欄位標籤依材料陣列順序顯示, 原始路徑一併列出.')));
    const ngp=makeField(t('城鎮 NG+ 等級'),['ngp']);if(ngp)grid.append(ngp);
    for(let i=0;i<materials.length;i++){const f=makeField(materials[i],['materials',String(i)]);if(f)grid.append(f);}
  }else{
    appendRunNotice(pane);
    if(section().readOnly)pane.append(element('p','section-note',t('這是存檔中的初始角色記錄. 職業與名稱尚未保存, 工具不會將它當成完整角色或新增缺少欄位.')));
    pane.append(element('p','section-note',t('等級與經驗值分別儲存, 不會自動連動. 此處不會變更職業或解鎖 DLC.')));
    for(const [key,label]of basicFields){const f=makeField(label,[key]);if(f)grid.append(f);}
  }
  pane.append(grid);
}
function renderAttributes(){
  const pane=$('attributes');pane.replaceChildren();
  if(current===0){pane.append(element('p','empty-note',t('請先從左側選擇一個角色.')));return;}
  appendRunNotice(pane);
  pane.append(element('p','section-note',t('手動投入點數只代表你分配過的點數. 遊戲面板還包含職業基礎, 升級成長, 藥劑, 成就, 裝備與增益, 因此兩者不會相同.')));
  renderPointSummary(pane);
  const grid=element('div','fields-grid');
  for(const[key,label]of attributes){for(const[prefix,suffix]of[['picked-',t('手動投入點數')],['elixir-',t('藥劑永久加成')]]){const f=makeField(`${t(label)} / ${t(suffix)}`,[prefix+key]);if(f)grid.append(f);}}
  pane.append(grid);
}
function appendRunNotice(pane){
  const run=section()?.run;
  if(run?.present)pane.append(element('p','run-notice',t('此角色有已保存的冒險進度: {scene}. 遊戲關閉後仍會保留, 不代表程式正在執行. 匯出會原樣保留這段進度, 不會清除冒險.',{scene:run.sceneName})));
}
function featureNote(pane,text){pane.append(element('p','section-note',t(text)));}
function featureButton(label,action){
  const b=element('button','button',t(label));b.type='button';b.dataset.featureAction='true';
  b.disabled=busy||!state.checksumValid||section()?.readOnly;
  b.addEventListener('click',()=>guarded(action));return b;
}
function draftInput(parent,key,label,fallback,{min=0,max=2147483647}={}){
  const wrap=element('label','field');wrap.append(element('span','field-label',t(label)));
  const input=element('input');input.type='number';input.min=String(min);input.max=String(max);input.step='1';input.required=true;
  input.value=featureDraft[key]??String(fallback);input.setAttribute('aria-label',t(label));
  input.disabled=!state.checksumValid||section()?.readOnly;input.addEventListener('input',()=>featureDraft[key]=input.value);
  wrap.append(input);parent.append(wrap);return input;
}
function readInteger(input){if(!input.reportValidity())throw new Error(t('請輸入範圍內的整數.'));const n=Number(input.value);if(!Number.isSafeInteger(n))throw new Error(t('請輸入範圍內的整數.'));return n;}
function masteryLabel(id){const entry=state.masteryCatalog?.find(e=>e.id===id);return entry?t(entry.name):`ID ${id}`;}
function makeQualityField(path){
  const f=fieldBy(path);if(!f)return null;
  const wrap=element('label','field');wrap.append(element('span','field-label',t('裝備品質')));
  const select=element('select');select.setAttribute('aria-label',t('裝備品質'));
  for(const [value,label]of [['1','普通'],['2','優良'],['4','稀有'],['8','史詩']]){const o=element('option','',t(label));o.value=value;select.append(o);}
  select.value=localValue(f);select.disabled=!state.checksumValid||!f.editable;
  select.classList.toggle('changed',f.changed||pending.has(keyFor(current,path)));
  select.addEventListener('change',()=>{stage(f,select.value);select.classList.toggle('changed',f.changed||pending.has(keyFor(current,path)));});
  wrap.append(select,element('div','field-meta',path.join(' / ')));return wrap;
}
function renderMastery(){
  const pane=$('mastery');pane.replaceChildren();
  if(current===0||section()?.readOnly){featureNote(pane,'請先從左側選擇一個角色.');return;}
  featureNote(pane,'調整已保存的武器或法術專精等級. 專精與技能共用點數來源, 本頁不推算遊戲最終剩餘技能點.');
  featureNote(pane,'已識別 11 種武器專精, 可為角色新增分配. 其他未知專精保留 ID. 專精等級上限為 INT32 最大值 2147483647, 等級 0 代表取消投入.');
  const grid=element('div','fields-grid');
  for(const m of section().masteries||[]){const f=makeField(`${masteryLabel(m.id)} / ID ${m.id}`,m.path);if(f)grid.append(f);}
  pane.append(grid);
  if(!(state.masteryIds||[]).length){featureNote(pane,'此存檔尚無可驗證的專精. 請先在遊戲中學習並儲存一次.');return;}
  const form=element('div','feature-box');form.append(element('h3','',t('分配武器專精')));
  const select=element('select');select.setAttribute('aria-label',t('專精識別碼'));
  for(const id of state.masteryIds){const o=element('option','',`${masteryLabel(id)} / ID ${id}`);o.value=id;select.append(o);}
  if(state.masteryIds.includes(featureDraft.masteryId))select.value=featureDraft.masteryId;
  select.addEventListener('change',()=>featureDraft.masteryId=select.value);form.append(select);
  const input=draftInput(form,'masteryLevel','專精目標等級',1);
  form.append(featureButton('套用專精分配',async()=>{
    const level=readInteger(input),id=select.value,block=current;await applyPending();
    state=await post('/api/mastery',{revision:state.revision,block,id,level});render();notify(t('專精分配已套用至記憶體, 請匯出存檔.'),true);
  }));pane.append(form);
}
function renderEquipment(){
  const pane=$('equipment');pane.replaceChildren();
  featureNote(pane,'裝備等級與強化等級 (額外等級) 的輸入上限為 INT32 最大值 2147483647. 新增使用既有裝備作為範本, 保留物品 ID, 配色與詞綴.');
  featureNote(pane,'超過遊戲原生範圍的數值可能被遊戲修正或產生溢位. 品質修改不會自動新增或重骰詞綴; 傳奇與特殊物品使用其他規則, 此處提供四種一般裝備品質.');
  const destinations=(state.destinations||[]).filter(d=>d.block===current);
  const templates=(state.sections||[]).flatMap(s=>(s.items||[]).map(item=>({...item,block:s.index,owner:s.index===0?t('城鎮'):s.name||classLabel(s.classId)})));
  if(destinations.length&&templates.length&&state.checksumValid&&!section()?.readOnly){
    const form=element('div','feature-box');form.append(element('h3','',t('新增武器或裝備')));
    featureNote(form,'從任一角色或倉庫複製一件裝備到目前選取的背包或倉庫. 來源裝備會保留.');
    const grid=element('div','fields-grid');
    function selectField(label,options,key){
      const wrap=element('label','field');wrap.append(element('span','field-label',t(label)));const select=element('select');
      select.setAttribute('aria-label',t(label));for(const [value,text]of options){const o=element('option','',text);o.value=value;select.append(o);}
      if(options.some(o=>o[0]===featureDraft[key]))select.value=featureDraft[key];
      select.addEventListener('change',()=>featureDraft[key]=select.value);wrap.append(select);grid.append(wrap);return select;
    }
    const source=selectField('裝備範本',templates.map(i=>[keyFor(i.block,i.path),`${i.owner} / ${i.container==='equipped'?t('已裝備'):i.container} / #${Number(i.path.at(-1))+1} / ID ${i.id}`]),'itemSource');
    const target=selectField('新增目的地',destinations.map(d=>[keyFor(d.block,d.path),current===0?`${t('倉庫')} / ${d.name}`:t('角色背包')]),'itemTarget');
    const level=draftInput(grid,'itemLevel','新增裝備等級',1,{min:1,max:2147483647});
    const upgrade=draftInput(grid,'itemUpgrade','新增裝備強化',0,{min:0,max:2147483647});
    const copyQuality=selectField('新增裝備品質',[['',t('沿用範本')],['1',t('普通')],['2',t('優良')],['4',t('稀有')],['8',t('史詩')]],'itemQuality');form.append(grid);
    form.append(featureButton('複製新增一件',async()=>{
      const [sourceBlock,sourcePath]=JSON.parse(source.value),[block,path]=JSON.parse(target.value);
      const itemLevel=readInteger(level),itemUpgrade=readInteger(upgrade),quality=copyQuality.value?Number(copyQuality.value):null;await applyPending();
      state=await post('/api/copy-item',{revision:state.revision,source:{block:sourceBlock,path:sourcePath},target:{block,path},level:itemLevel,upgrade:itemUpgrade,quality});
      render();notify(t('已新增一件裝備至記憶體, 請匯出存檔.'),true);
    }));pane.append(form);
  }else if(!templates.length)featureNote(pane,'此存檔沒有可複製的裝備. 請先在遊戲中取得並儲存裝備.');
  featureNote(pane,'新增裝備以容器為單位記錄修改. 還原該容器時, 其中的新增與後續編輯會一起還原.');
  const items=section()?.items||[];pane.append(element('h3','feature-heading',t('目前裝備記錄: {count} 件',{count:items.length})));
  const quality={1:'普通',2:'優良',4:'稀有',8:'史詩'};
  for(const item of items){
    const card=element('details','equipment-card');
    card.append(element('summary','',`${item.container==='equipped'?t('已裝備'):item.container} / #${Number(item.path.at(-1))+1} / ID ${item.id} / ${t(quality[item.quality]||'未知')} / Lv.${item.level} +${item.upgrade}`));
    const grid=element('div','fields-grid');
    const qualityField=makeQualityField([...item.path,'0']);if(qualityField)grid.append(qualityField);
    for(const [label,index]of [['裝備等級','3'],['強化等級','4']]){const f=makeField(label,[...item.path,index]);if(f)grid.append(f);}
    card.append(grid,element('p','field-meta',t('保留 {count} 個詞綴及原始識別資料.',{count:item.modifierCount})));pane.append(card);
  }
}
function renderChapel(){
  const pane=$('chapel');pane.replaceChildren();
  if(current!==0){featureNote(pane,'教堂資源由城鎮共用. 請從左側選擇城鎮.');return;}
  featureNote(pane,'直接設定教堂復活用途的捐贈資源餘額, 不會從背包扣款. 這是可用餘額, 並非歷史總捐贈量或額外屬性點.');
  const labels={gold:'金錢',wood:'木材',stone:'石材',iron:'鐵',crystals:'水晶',dust:'粉塵',ore:'礦石'};
  const grid=element('div','fields-grid');for(const donation of section()?.donations||[]){const f=makeField(labels[donation.material],donation.path);if(f)grid.append(f);}
  pane.append(grid);if(!grid.children.length)featureNote(pane,'尚無可辨識的教堂捐贈記錄. 請先在遊戲中建立城鎮進度並捐贈一次.');
}
function pointValues(){
  const summary=section()?.attributePoints;if(!summary?.available)return null;
  function integer(path){const f=fieldBy([path]);return BigInt((f?localValue(f):'0').trim().replaceAll(',',''));}
  try{
    const earned=(integer('level')-1n)*BigInt(summary.statsPerLevel),bonus=integer('bonus-stats');
    const allocated=attributes.reduce((sum,[key])=>sum+integer('picked-'+key),0n);
    const reward=summary.includesAccomplishmentRewards?BigInt(summary.accomplishment):0n;
    return {earned:earned.toString(),bonus:bonus.toString(),allocated:allocated.toString(),reward:summary.includesAccomplishmentRewards?reward.toString():t('未取得'),remaining:(earned+bonus+reward-allocated).toString()};
  }catch{return null;}
}
function renderPointSummary(pane){
  const summary=section()?.attributePoints;if(!summary?.available)return;
  const container=element('div','point-summary');
  for(const[key,label]of[['earned',t('升級取得')],['bonus',t('額外來源')],['allocated',t('手動已投入')],['reward',t('成就獎勵')],['remaining',summary.includesAccomplishmentRewards?t('剩餘可分配點數'):t('基礎剩餘 (未含成就)')]]){
    const card=element('div','point-card');card.append(element('span','muted',t(label)));const value=element('strong');value.dataset.pointValue=key;card.append(value);container.append(card);
  }
  pane.append(container,element('p','section-note',t('剩餘 = (等級 - 1) x {perLevel} + 額外來源 + 成就獎勵 - 五種手動投入點數總和. {detail}',{perLevel:summary.statsPerLevel,detail:t(summary.includesAccomplishmentRewards?t('成就獎勵已依本機基礎遊戲規則與此存檔統計計算; Mod 可能改變規則.'):t('尚未取得完整成就規則, 此處不把基礎剩餘冒充遊戲最終剩餘點數.'))})));
  refreshPointSummary();
}
function refreshPointSummary(){const values=pointValues();for(const node of document.querySelectorAll('[data-point-value]'))node.textContent=values?.[node.dataset.pointValue]??t('輸入中');}
function renderTable(){
  const s=section();if(!s)return;$('field-rows').replaceChildren();const query=$('search').value.trim().toLowerCase();let count=0;
  for(const f of s.fields){
    const value=localValue(f),path=f.path.join(' / ');if(query&&!`${path} ${value}`.toLowerCase().includes(query))continue;
    count++;if(count>600)continue;
    const tr=element('tr',(f.changed||pending.has(keyFor(current,f.path)))?'changed':'');
    const type=element('td');type.append(element('span','type-tag',f.kind));
    tr.append(element('td','path',path),type,element('td','value',value));const action=element('td');
    if(f.editable&&state.checksumValid){const button=element('button','button mini',t('編輯'));button.addEventListener('click',()=>openEdit(f));action.append(button);}else action.append(element('span','muted',t('唯讀')));
    tr.append(action);$('field-rows').append(tr);
  }
  $('field-count').textContent=t('符合 {count} 個欄位{limit}. Binary 與向量資料僅供檢視.',{count,limit:count>600?t(' / 目前顯示前 600 筆, 請縮小搜尋範圍'):''});
}
function selectTab(name){
  tab=name;for(const button of document.querySelectorAll('[data-tab]')){const selected=button.dataset.tab===name;button.classList.toggle('active',selected);button.setAttribute('aria-selected',String(selected));}
  for(const name of['basic','attributes','mastery','equipment','chapel','advanced'])$(name).hidden=name!==tab;if(name==='advanced')renderTable();
}
function updateStatus(){
  refreshPointSummary();
  const changedKeys=new Set((state.changeList||[]).map(c=>keyFor(c.block,c.path)));
  for(const key of pending.keys())changedKeys.add(key);
  $('changes-count').textContent=String(changedKeys.size);
  $('draft-status').textContent=pending.size?t('{pending} 項表單修改待套用 / {applied} 項已套用',{pending:pending.size,applied:state.changes||0}):state.changes?t('{count} 項已套用{exported}',{count:state.changes,exported:t(lastExportRevision===state.revision?t(' / 此版本已匯出'):t(' / 尚未匯出'))}):t('尚無修改');
  $('apply-btn').disabled=busy||pending.size===0;
}
function openEdit(f){editTarget={block:current,field:f};$('edit-path').textContent=f.path.join(' / ');$('edit-kind').textContent=t('型別: {kind}',{kind:f.kind});$('edit-value').value=localValue(f);$('edit-dialog').showModal();$('edit-value').focus();}
$('edit-form').addEventListener('submit',event=>{event.preventDefault();if(!editTarget)return;try{validate(editTarget.field,$('edit-value').value);stage(editTarget.field,$('edit-value').value,editTarget.block);$('edit-dialog').close();renderPanel();}catch(e){$('edit-value').setCustomValidity(e.message);$('edit-value').reportValidity();}});
$('edit-value').addEventListener('input',()=>$('edit-value').setCustomValidity(''));
$('cancel-edit').addEventListener('click',()=>$('edit-dialog').close());
async function showChanges(){await applyPending();renderChanges();if(!$('changes-dialog').open)$('changes-dialog').showModal();}
function renderChanges(){
  $('change-rows').replaceChildren();
  for(const c of state.changeList||[]){
    const tr=element('tr');const sec=state.sections.find(s=>s.index===c.block);const label=c.block===0?t('城鎮'):classLabel(sec?.classId);
    tr.append(element('td','path',`${label} / ${c.path.join(' / ')}`),element('td','value',c.before),element('td','value',c.after));
    const action=element('td');const b=element('button','button mini',t('還原'));b.addEventListener('click',()=>guarded(async()=>{state=await post('/api/revert',{revision:state.revision,block:c.block,path:c.path});render();renderChanges();}));action.append(b);tr.append(action);$('change-rows').append(tr);
  }
  if(!(state.changeList||[]).length){const tr=element('tr');const td=element('td','empty-note',t('目前沒有修改.'));td.colSpan=4;tr.append(td);$('change-rows').append(tr);}
}
$('reset-btn').addEventListener('click',()=>guarded(async()=>{state=await post('/api/reset',{revision:state.revision});pending.clear();render();renderChanges();}));
$('close-changes').addEventListener('click',()=>$('changes-dialog').close());
$('changes-btn').addEventListener('click',()=>guarded(showChanges));
$('apply-btn').addEventListener('click',()=>guarded(async()=>{await applyPending();notify(t('表單修改已套用至記憶體. 原始檔案未變動.'),true);}));
$('export-btn').addEventListener('click',()=>guarded(async()=>{
  await applyPending();const response=await request('/api/export',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({revision:state.revision})});
  const url=URL.createObjectURL(await response.blob());const a=document.createElement('a');a.href=url;a.download=state.exportFileName;document.body.append(a);a.click();a.remove();setTimeout(()=>URL.revokeObjectURL(url),60000);
  lastExportRevision=state.revision;updateStatus();notify(t('已送交瀏覽器下載 {name}. 請依下方安裝說明放入存檔資料夾. 原始檔案未變動.',{name:state.exportFileName}),true);
}));
$('open-btn').addEventListener('click',()=>$('file-input').click());$('drop-zone').addEventListener('click',()=>$('file-input').click());
$('file-input').addEventListener('change',async e=>{await openFile(e.target.files[0]);e.target.value='';});
for(const name of['dragover','dragleave','drop'])$('drop-zone').addEventListener(name,event=>{event.preventDefault();$('drop-zone').classList.toggle('dragover',name==='dragover');if(name==='drop')openFile(event.dataTransfer.files[0]);});
document.querySelectorAll('[data-tab]').forEach(b=>b.addEventListener('click',()=>selectTab(b.dataset.tab)));
$('search').addEventListener('input',renderTable);
$('shutdown-btn').addEventListener('click',()=>guarded(async()=>{if(dirty()&&!confirm(t('還有未匯出的修改. 確定結束工具?')))return;await post('/api/shutdown',{revision:state.revision});stopped=true;pending.clear();state={loaded:false,revision:0};render();$('shutdown-btn').disabled=true;notify(t('本機 Java 服務已結束. 可以關閉此分頁.'),true);}));
window.addEventListener('beforeunload',event=>{if(!stopped&&dirty()){event.preventDefault();event.returnValue='';}});

function acceptState(next){featureDraft={};state=next;pending.clear();current=0;lastExportRevision=-1;tab='basic';$('search').value='';$('catalog-panel').open=false;render();}
let catalogState=null;
async function refreshCatalog(){catalogState=await(await request('/api/catalog')).json();renderCatalog();}
function renderCatalog(){
  const catalog=catalogState;if(!catalog)return;$('save-list').replaceChildren();
  $('catalog-status').textContent=catalog.entries.length?t('找到 {count} 組存檔. 每組以檔案修改時間選出最新版本, 開啟前會再次掃描.',{count:catalog.entries.length}):t('尚未找到可用存檔. 可手動載入, 或使用 --game-dir / --steam-dir 指定安裝位置後重開工具.');
  for(const entry of catalog.entries){
    const card=element('article','save-card');
    card.append(element('span','badge',entry.kind==='steam'?'Steam Cloud':entry.kind==='recovery'?t('復原備份'):t('本機存檔')),element('h3','',t('存檔 {slot}',{slot:entry.slot})),element('p','',sourceLabel(entry)),element('p','mono',entry.directory),element('p','',t('{name} / {count} 份輪替檔',{name:entry.fileName,count:entry.candidates})),element('p','muted',t('最後修改: {time}',{time:new Date(entry.modified).toLocaleString(I18N.locale())})));
    if(entry.tied)card.append(element('p','small-note',t('有多份檔案時間相同, 目前依檔名排序選取.')));
    const button=element('button','button',t('開啟最新版本'));button.addEventListener('click',()=>{
      if(busy)return;if(dirty()&&!confirm(t('目前有尚未匯出的修改. 開啟另一份存檔並放棄這些修改?')))return;
      guarded(async()=>{acceptState(await post('/api/open-profile',{revision:state.revision,id:entry.id}));notify(t('已讀入 {name}. 原始檔案未變動.',{name:state.fileName}),true);});
    });card.append(button);$('save-list').append(card);
  }
  for(const location of catalog.locations)if(location.error)$('save-list').append(element('p','small-note',`${location.directory}: ${I18N.error(location.error)}`));
}
function renderInstallHelp(){
  const source=state.source||{},name=state.exportFileName,slot=name.replace('.hps','');
  $('install-help').replaceChildren(element('h3','',t('如何使用匯出的 {name}',{name})),element('p','',t('存放位置: {directory}',{directory:source.directory||t('遊戲安裝資料夾內的 saves 資料夾')})),element('p','',t('新增存檔: 將 {name} 重新命名為尚未使用的數字.hps, 貼入存檔資料夾, 再從遊戲的存檔設定檔選單選取.',{name})),element('p','',t('替換原存檔: 先關閉遊戲並把原檔另存備份, 移除同編號的 {slot}.hps, {slot}_*.hps 及其 .bak 備份, 再貼入修改後的 {name}. 只處理這個編號, 保留其他存檔.',{slot,name})));
  if(source.kind==='steam')$('install-help').append(element('p','', t('Steam Cloud: 這裡是本機同步副本. 替換前先關閉遊戲並暫停此遊戲的 Steam Cloud, 遊戲內確認修改後再恢復同步. 也可先匯入本機存檔, 再透過遊戲的存檔選單複製到雲端.')));
  if(source.kind==='recovery')$('install-help').append(element('p','', t('這是復原備份來源. 請將修改版放入遊戲安裝資料夾的 saves, 而不是放回復原備份資料夾.')));
}
$('scan-btn').addEventListener('click',()=>guarded(async()=>{await refreshCatalog();$('catalog-panel').open=true;}));

function sourceLabel(entry){
  if(entry.kind==='steam'){const account=entry.source.match(/\d+$/)?.[0];return account?t('Steam Cloud / 帳號 {account}',{account}):'Steam Cloud';}
  return t(entry.kind==='recovery'?'遊戲復原備份':'遊戲本機存檔');
}
function applyLanguage(){
  I18N.applyStatic();render();renderCatalog();
  if($('changes-dialog').open)renderChanges();
  if(editTarget)$('edit-kind').textContent=t('型別: {kind}',{kind:editTarget.field.kind});
  if(notice)notify(I18N.displayed(notice),noticeSuccess);
  for(const input of document.querySelectorAll('input'))input.setCustomValidity('');
}
$('language-btn').addEventListener('click',()=>guarded(async()=>{
  const language=I18N.language()==='en'?'zh':'en';
  const preference=await post('/api/language',{revision:state.revision,language});
  I18N.setLanguage(language);applyLanguage();
  if(!preference.persisted)notify(t('語言偏好未能儲存, 本次切換仍已套用'));
}));
I18N.applyStatic();
guarded(async()=>{
  if(!token)throw new Error(t('缺少本機工作階段. 請重新開啟 HoH2SaveEditor.exe.'));
  const preference=await(await request('/api/preferences')).json();I18N.setLanguage(preference.language);I18N.applyStatic();
  state=await(await request('/api/state')).json();render();await refreshCatalog();
});
