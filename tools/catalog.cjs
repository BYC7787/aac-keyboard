// Run at repository root with Playwright, Chromium and Noto Sans CJK KR.
const { chromium } = require('playwright');
const fs = require('node:fs');
const path = require('node:path');
const dir = process.argv[2] || 'build/catalog';
fs.mkdirSync(dir,{recursive:true});
const assets = 'src/main/assets';
const records = fs.readFileSync(assets+'/cards.tsv','utf8').trim().split(/\r?\n/).slice(1).map(line=>{
  const [id,area,emoji,label] = line.split('\t');
  return {id,area,emoji,label};
});
const groups = records.filter(c=>c.id===c.area);
const input = records.filter(c=>c.id!==c.area);
const pages = [groups,...groups.map(g=>input.filter(c=>c.area===g.id))];
const total = pages.length + 1;
const two = n=>String(n).padStart(2,'0');
const img = (style,id,size) => {
  const src = fs.readFileSync(assets+'/'+style+'/'+id+'.jpg').toString('base64');
  return `<img width="${size}" height="${size}" src="data:image/jpeg;base64,${src}">`;
};
const pair = (id,size)=>img('drawing',id,size)+img('photo',id,size);
const footer = i=>`<footer><span>그림과 실사는 AI로 제작한 교육용 이미지입니다.</span><strong>${two(i+1)}　/　${total}</strong></footer>`;
const examples = {
  '음식':['물 주세요','음식에서 ‘물’을 고른 다음 표현에서 ‘주세요’를 골라요.'],
  '감정':['싫어요 그만','기분을 말하고, 상대에게 바라는 행동을 덧붙일 수 있어요.'],
  '사람':['선생님 도와줘','‘나’는 내 가슴을, ‘너’는 상대를 가리키는 손을 살펴보세요.'],
  '장소':['화장실 가요','‘학교’는 건물 전체, ‘교실’은 책상과 칠판이 있는 방이에요.'],
  '행동':['물 마셔요','‘물’은 컵, ‘마셔요’는 컵을 입에 댄 모습이에요.'],
  '여가':['공룡 그려줘','여가에서 ‘공룡’을 고른 다음 AI에서 ‘그려줘’를 골라요.'],
  'AI':['쉽게 알려줘','‘쉽게’의 두 조각 퍼즐과 ‘짧게’의 짧은 리본은 뜻을 떠올리는 단서예요.'],
  '질문':['축구 언제','‘언제’에는 시계, ‘어디’에는 지도, ‘얼마’에는 돈이 있어요.'],
  '학교':['급식 언제','‘공부’는 책을 읽는 모습, ‘숙제’는 집 모형 옆에서 쓰는 모습이에요.']
};
let html = `<!doctype html><html lang="ko"><meta charset="utf-8"><title>그림키보드 · 그림과 실사 카드 목록</title>
<style>
@page{size:A4;margin:0}*{box-sizing:border-box}body{font-family:"Noto Sans CJK KR",sans-serif;margin:0;color:#172e4d}
section{width:210mm;height:296mm;padding:12mm;position:relative;break-after:page;background:white}section:last-child{break-after:auto}
header,footer{display:flex;justify-content:space-between;align-items:center}
header{color:#185dcc;font-size:15px;font-weight:700;letter-spacing:.5px}
h1{font-size:34px;margin:12px 0 4px}p{margin:0 0 22px;color:#465976;font-size:16px}
main{display:grid;grid-template-columns:1fr 1fr;gap:9px}
article{display:flex;align-items:center;gap:6px;padding:8px;background:#f0f5fb;border-radius:16px;break-inside:avoid}
img{border-radius:10px;object-fit:cover}b{font-size:19px;white-space:nowrap;margin-left:auto;text-align:center;flex-grow:1}
small{display:block;color:#596e89;font-size:12px;letter-spacing:1px;font-weight:500;margin-top:4px}
footer{position:absolute;bottom:10mm;left:12mm;right:12mm;border-top:1px solid #cedae8;padding-top:10px;font-size:13px;color:#46617e}
.example{padding:18px 22px;border-radius:16px;background:#eff6ff}.example b{color:#185dcc;margin-right:12px}aside{margin-top:22px;color:#3d577a;font-size:16px;line-height:1.65}
h2{font-size:19px;color:#185dcc;margin:23px 0 12px}
.time{display:flex;margin-bottom:10px;gap:10px;background:#f0f5fb;padding:10px;border-radius:16px;align-items:center}
.time div{margin-left:14px;font-size:16px;line-height:1.7}.time strong{font-size:21px;display:block}
.timeline{display:flex;justify-content:space-between;text-align:center;font-weight:700;background:#ecf3fc;padding:16px;border-radius:16px}
.timeline img{display:block;margin:0 auto 6px}
</style>`;
pages.forEach((p,i)=>{
 const size = p.length>10 ? 115 : 116;
 const title = i ? groups[i-1].label : '첫 화면에서 영역 고르기';
 html+=`<section><header><span>그림키보드　 /　 그림과 실사</span><span>${i?'영역 '+two(i)+'　·　'+p.length+'장':groups.length+'개 영역　·　'+input.length+'장'}</span></header>
 <h1>${title}</h1>
 <p>${i?'왼쪽은 그림, 오른쪽은 실사예요. 어떤 모양을 골라도 같은 말이 입력돼요.':'아래에서 영역을 찾아 해당 쪽을 펼쳐 보세요. 두 모양의 카드가 나란히 있어요.'}</p>
 <main>${p.map((c,j)=>`<article>${pair(c.id,size)}<b>${c.label}<small>${i?'#'+String(c.id).padStart(3,'0'):j+2+'쪽'}</small></b></article>`).join('')}</main>
 ${examples[title] ? `<aside class="example"><b>입력 예시</b>${examples[title][0]}<br>${examples[title][1]}</aside>` : ""}
 ${title==='시간'?'<aside>‘어제·오늘·내일’은 아이가 자고 일어나는 장면을 기준으로 만들었어요.<br>마지막 쪽에서 세 카드를 함께 비교해 보세요.</aside>':''}
 ${footer(i)}</section>`;
});
html+=`<section><header><span>그림키보드　 /　 함께 살펴보기</span><span>시간 카드</span></header>
<h1>어제, 오늘, 내일</h1>
<p>밤에 한 번 자고 일어나는 일을 기준으로 세 날을 구분해 보세요.</p>
<h2>한 장씩 고를 때</h2>
${[[101,'어제','밝은 낮이 지나고 밤에 잤어요.','“어제는 뭘 했지?”'],[99,'오늘','지금 깨어 있는 나를 가리켜요.','“오늘은 뭘 하고 있지?”'],[100,'내일','오늘 밤에 자고 일어나면 새날이에요.','“내일은 뭘 할까?”']].map(([id,label,a,b])=>`<div class="time">${pair(id,114)}<div><strong>${label}</strong>${a}<br>${b}</div></div>`).join('')}
<h2>세 날을 함께 볼 때</h2>
<div class="timeline">${[[88,'어제 공부했어요'],[53,'밤에 자요'],[99,'오늘이에요'],[53,'밤에 자요'],[62,'내일 축구해요']].map(([id,t])=>`<div>${img('photo',id,102)}${t}</div>`).join('')}</div>
<aside>날짜를 숫자나 방향으로만 표시하면 ‘이전·다음’과 혼동할 수 있어요. 학생이 두 장면을 읽기 어려워하면 위 예시처럼 어제 한 일과 내일 할 일을 함께 놓고 오늘부터 짚어 보세요.</aside>
${footer(pages.length)}</section></html>`;
(async()=>{
 const browser=await chromium.launch({executablePath:process.env.CHROMIUM||'/usr/bin/chromium',args:['--disable-dev-shm-usage']});
 try {
 const page=await browser.newPage({viewport:{width:800,height:1120}});
 await page.setContent(html);
 await page.evaluate(()=>document.fonts.ready);
 const issues=await page.evaluate(()=>[...document.querySelectorAll('article,aside,.time,.timeline')].filter(a=>a.scrollWidth>a.clientWidth||a.getBoundingClientRect().bottom>a.closest('section').querySelector('footer').getBoundingClientRect().top).map(a=>a.innerText));
 if(issues.length) throw Error(issues);
 await page.pdf({path:path.join(dir,'AAC-cards.pdf'),printBackground:true,preferCSSPageSize:true});
 await page.locator('section').last().screenshot({path:path.join(dir,'time.png')});
 await page.addStyleTag({content:`
 section{display:none}section:not(:last-child){display:block;width:auto;height:auto;padding:12px;margin:4px;border-radius:18px;break-after:auto}
 body{display:grid;grid-template-columns:repeat(2,1fr);gap:4px;background:#e3edf9;padding:10px;width:1900px}
 section:first-child{grid-column:1 / 3}
 header,p,footer,aside{display:none}h1{font-size:24px;margin:0 0 12px 6px}main{grid-template-columns:repeat(4,1fr);gap:6px}
 section:first-child main{grid-template-columns:repeat(6,1fr)}
 article{padding:6px;gap:2px}img{width:66px;height:66px}b{font-size:15px}small{font-size:10px}`});
 await page.screenshot({path:path.join(dir,'pairs.png'),fullPage:true});
 console.log(records.length+' pairs, '+total+' pages');
 }finally{await browser.close()}
})();
