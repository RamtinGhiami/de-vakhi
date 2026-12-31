const en = new URLSearchParams(location.search).get("lang")==="en";
if(en){
 document.documentElement.lang="en";document.documentElement.dir="ltr";
 document.title="De Vakhi! | Android mission alarm";
 document.querySelectorAll("[data-en]").forEach(el=>el.textContent=el.dataset.en);
 const lang=document.querySelector(".lang"); lang.href="./";lang.textContent="فارسی";
}
const img=document.querySelector("#shot");
document.querySelectorAll("[data-img]").forEach(btn=>btn.onclick=()=>{
 document.querySelectorAll("[data-img]").forEach(b=>b.setAttribute("aria-pressed",b===btn));
 img.src=btn.dataset.img+".png";img.alt=btn.textContent;
});
const share=document.querySelector("#share");
share.onclick=async()=>{
 const url=location.href.split("#")[0];
 try{
 if(navigator.share)await navigator.share({title:document.title,url});
 else{await navigator.clipboard.writeText(url);share.textContent=en?"Link copied":"پیوند کپی شد"}
 }catch(e){if(e.name!=="AbortError")prompt(en?"Copy link":"کپی پیوند",url)}
};
