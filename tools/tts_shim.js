/* Vocabulary Defense app Android: WebView không có speechSynthesis → giả lập bằng VocabNative (TextToSpeech của máy).
   Chạy ở trang chính (index.html) và được hub chèn vào đầu mỗi game nhúng (window.__ttsShimSrc). Không có VocabNative → không làm gì. */
(function(){
  var N=window.VocabNative||(window.parent&&window.parent!==window&&window.parent.VocabNative);
  try{if(!window.__ttsShimSrc&&document.currentScript)window.__ttsShimSrc=document.currentScript.textContent}catch(e){}
  if(!N||typeof N.speak!=='function')return;
  var Q={},L={voiceschanged:[]};
  function U(t){this.text=t==null?'':String(t);this.lang='';this.rate=1;this.pitch=1;this.volume=1;this.voice=null;this.onstart=this.onend=this.onerror=this.onboundary=null}
  function mk(a){var out=[];try{out=JSON.parse(a||'[]')}catch(e){}return out.map(function(l){return{lang:l,name:'Android '+l,voiceURI:'android-'+l,localService:true,'default':l==='en-US'}})}
  var V=mk(N.voices&&N.voices());
  var S={speaking:false,pending:false,paused:false,onvoiceschanged:null,
    getVoices:function(){return V.slice()},
    speak:function(u){if(!u)return;var k=N.nextId();Q[k]=u;S.speaking=true;
      N.speak(k,String(u.text||''),String(u.lang||(u.voice&&u.voice.lang)||'en-US'),+u.rate||1,+u.pitch||1,u.volume==null?1:+u.volume)},
    cancel:function(){Q={};S.speaking=false;try{N.stop()}catch(e){}},
    pause:function(){},resume:function(){},
    addEventListener:function(t,f){(L[t]=L[t]||[]).push(f)},
    removeEventListener:function(t,f){var a=L[t]||[],i=a.indexOf(f);if(i>=0)a.splice(i,1)}};
  window.__ttsLocal=function(k,ok,start){var u=Q[k];if(!u)return;
    if(start){try{u.onstart&&u.onstart({utterance:u})}catch(e){}return}
    delete Q[k];S.speaking=Object.keys(Q).length>0;try{var f=ok?u.onend:u.onerror;f&&f({utterance:u,error:ok?undefined:'synthesis-failed'})}catch(e){}};
  window.__ttsVoicesLocal=function(a){V=mk(JSON.stringify(a||[]));var ev={type:'voiceschanged'};try{S.onvoiceschanged&&S.onvoiceschanged(ev)}catch(e){}(L.voiceschanged||[]).forEach(function(f){try{f(ev)}catch(e){}})};
  if(window.parent===window){ // trang chính: nhận tin từ Android rồi chuyển cho mọi khung game
    var walk=function(w,fn){try{fn(w)}catch(e){}try{for(var i=0;i<w.frames.length;i++)walk(w.frames[i],fn)}catch(e){}};
    window.__ttsDone=function(k,ok){walk(window,function(w){w.__ttsLocal&&w.__ttsLocal(k,ok,false)})};
    window.__ttsStart=function(k){walk(window,function(w){w.__ttsLocal&&w.__ttsLocal(k,1,true)})};
    window.__ttsVoices=function(a){walk(window,function(w){w.__ttsVoicesLocal&&w.__ttsVoicesLocal(a)})};
  }
  window.SpeechSynthesisUtterance=U;
  try{Object.defineProperty(window,'speechSynthesis',{value:S,configurable:true,writable:true})}catch(e){window.speechSynthesis=S}
})();
