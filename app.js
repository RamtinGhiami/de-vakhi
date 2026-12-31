const en = new URLSearchParams(location.search).get("lang")==="en";
if(en){
 document.documentElement.lang="en";document.documentElement.dir="ltr";
 document.title="De Vakhi! | Android mission alarm";
 document.querySelectorAll("[data-en]").forEach(el=>el.textContent=el.dataset.en);
 const lang=document.querySelector(".lang"); lang.href="./";lang.textContent="فارسی";
}
const img=document.querySelector("#shot");
const screens = en ? {home:"home-en.png",challenge:"progress-en.png"} : {home:"home.png",challenge:"challenge.png"};
if(en){
 img.src=screens.home;
 img.alt="Alarms";
 document.querySelectorAll("article b").forEach((el,i)=>el.textContent="0"+(i+1));
}
document.querySelectorAll("[data-img]").forEach(btn=>btn.onclick=()=>{
 document.querySelectorAll("[data-img]").forEach(b=>b.setAttribute("aria-pressed",b===btn));
 img.src=screens[btn.dataset.img];img.alt=btn.textContent;
 img.classList.remove("swap");void img.offsetWidth;img.classList.add("swap");
});
const goals = {
 move:{fa:["بیداری با حرکت","سه روز با مأموریت قدم، اسکات یا شنا","۰ از ۳ روز",3],en:["Wake with movement","Three mornings with steps, squats or push-ups","0 of 3 days",3]},
 snooze:{fa:["بدون تعویق","چهار روز بدون عقب انداختن زنگ","۰ از ۴ روز",4],en:["No snooze","Four mornings without delaying the alarm","0 of 4 days",4]},
 steady:{fa:["بیداری منظم","پنج روز بیداری موفق","۰ از ۵ روز",5],en:["Steady mornings","Five successful wake-ups","0 of 5 days",5]}
};
const board=document.querySelector("#board");
function showGoal(id){
 const g=goals[id][en?"en":"fa"];
 document.querySelector("#goal-title").textContent=g[0];
 document.querySelector("#goal-copy").textContent=g[1];
 document.querySelector("#goal-progress").textContent=g[2];
 const bars=document.querySelector("#goal-bars");
 bars.innerHTML="";
 for(let i=0;i<g[3];i++){const bar=document.createElement("i");if(i===0)bar.className="on";bars.appendChild(bar)}
 document.querySelectorAll(".pick").forEach(btn=>btn.setAttribute("aria-selected",btn.dataset.goal===id));
 board.classList.remove("swap");void board.offsetWidth;board.classList.add("swap");
}
document.querySelectorAll(".pick").forEach(btn=>btn.onclick=()=>showGoal(btn.dataset.goal));
if(en) showGoal("move");
const reduceMotion=matchMedia("(prefers-reduced-motion: reduce)").matches;
document.querySelectorAll("#faq details").forEach(item=>{
 const summary=item.querySelector("summary");
 const answer=item.querySelector(".answer");
 if(item.open){answer.style.height="auto";answer.style.opacity="1"}
 summary.addEventListener("click",event=>{
  event.preventDefault();
  if(item.dataset.animating)return;
  const opening=!item.open;
  if(reduceMotion){
   item.open=opening;
   answer.style.height=opening?"auto":"0px";
   answer.style.opacity=opening?"1":"0";
   return;
  }
  item.dataset.animating="1";
  if(opening){
   item.open=true;
   answer.style.height="0px";
   answer.style.opacity="0";
   requestAnimationFrame(()=>{
    answer.style.height=answer.scrollHeight+"px";
    answer.style.opacity="1";
   });
  }else{
   answer.style.height=answer.scrollHeight+"px";
   answer.style.opacity="1";
   requestAnimationFrame(()=>{
    answer.style.height="0px";
    answer.style.opacity="0";
   });
  }
  const finish=ev=>{
   if(ev.propertyName!=="height")return;
   answer.removeEventListener("transitionend",finish);
   if(opening)answer.style.height="auto";
   else item.open=false;
   delete item.dataset.animating;
  };
  answer.addEventListener("transitionend",finish);
 });
});
const share=document.querySelector("#share");
share.onclick=async()=>{
 const url=location.href.split("#")[0];
 try{
 if(navigator.share)await navigator.share({title:document.title,url});
 else{await navigator.clipboard.writeText(url);share.textContent=en?"Link copied":"پیوند کپی شد"}
 }catch(e){if(e.name!=="AbortError")prompt(en?"Copy link":"کپی پیوند",url)}
};
