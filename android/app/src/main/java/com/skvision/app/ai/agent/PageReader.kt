package com.skvision.app.ai.agent

/**
 * JS snippet injected into browser WebViews to collect a compact, non-sensitive page snapshot.
 * Passwords/OTP values are never included.
 */
object PageReader {
    const val SNAPSHOT_JS = """
(function(){
  function vis(el){
    if(!el) return false;
    var r=el.getBoundingClientRect();
    if(r.width<2||r.height<2) return false;
    var st=window.getComputedStyle(el);
    if(st.visibility==='hidden'||st.display==='none'||st.opacity==='0') return false;
    return r.bottom>0&&r.top<window.innerHeight&&r.right>0&&r.left<window.innerWidth;
  }
  function nameOf(el){
    return (el.getAttribute('aria-label')||el.getAttribute('title')||el.innerText||el.value||el.placeholder||el.alt||'').trim().slice(0,80);
  }
  function isSensitive(el){
    var t=(el.getAttribute('type')||'').toLowerCase();
    var n=(el.getAttribute('name')||'').toLowerCase();
    var a=(el.getAttribute('autocomplete')||'').toLowerCase();
    if(t==='password') return true;
    if(/otp|one.?time|cvv|card.?number|ssn|password|passwd|pin/.test(n+a+(el.id||''))) return true;
    return false;
  }
  var els=[];
  var nodes=document.querySelectorAll('a,button,input,textarea,select,[role="button"],[role="link"],[role="tab"],[role="menuitem"],[contenteditable="true"]');
  var i,el,n=0;
  for(i=0;i<nodes.length&&n<80;i++){
    el=nodes[i];
    if(!vis(el)) continue;
    if(isSensitive(el)){
      els.push({id:'s'+n,type:(el.tagName||'').toLowerCase(),role:el.getAttribute('role')||'',name:'[sensitive]',sensitive:true,
        x:Math.round(el.getBoundingClientRect().x),y:Math.round(el.getBoundingClientRect().y),
        w:Math.round(el.getBoundingClientRect().width),h:Math.round(el.getBoundingClientRect().height),enabled:!el.disabled});
      n++; continue;
    }
    var nm=nameOf(el);
    if(!nm && el.tagName!=='INPUT') continue;
    els.push({id:'e'+n,type:(el.tagName||'').toLowerCase(),role:el.getAttribute('role')||'',name:nm,placeholder:(el.placeholder||'').slice(0,40),
      sensitive:false,x:Math.round(el.getBoundingClientRect().x),y:Math.round(el.getBoundingClientRect().y),
      w:Math.round(el.getBoundingClientRect().width),h:Math.round(el.getBoundingClientRect().height),enabled:!el.disabled});
    n++;
  }
  var text='';
  try{ text=(document.body&&document.body.innerText||'').replace(/\\s+/g,' ').trim().slice(0,1200); }catch(e){}
  return JSON.stringify({title:document.title||'',url:location.href||'',text:text,elements:els,ts:Date.now()});
})()
"""

    const val CLICK_BY_NAME_JS_TEMPLATE = """
(function(target){
  function vis(el){
    var r=el.getBoundingClientRect();
    if(r.width<2||r.height<2) return false;
    var st=window.getComputedStyle(el);
    return st.visibility!=='hidden'&&st.display!=='none';
  }
  function nameOf(el){
    return (el.getAttribute('aria-label')||el.getAttribute('title')||el.innerText||el.value||el.placeholder||'').trim().toLowerCase();
  }
  var t=String(target||'').toLowerCase();
  if(!t) return 'no-target';
  var nodes=document.querySelectorAll('a,button,input,[role="button"],[role="link"],[role="tab"],[role="menuitem"]');
  for(var i=0;i<nodes.length;i++){
    var el=nodes[i];
    if(!vis(el)) continue;
    var nm=nameOf(el);
    if(nm && (nm===t || nm.indexOf(t)>=0)){
      try{ el.click(); return 'clicked:'+nm.slice(0,40); }catch(e){ return 'error'; }
    }
  }
  return 'not-found';
})(%s)
"""
}
