import {useEffect,useState} from 'react'
import {Wallet,TrendingUp,TrendingDown,Sparkles,Plus,Trash2,RefreshCw} from 'lucide-react'
import {ResponsiveContainer,PieChart,Pie,Cell,Tooltip} from 'recharts'
const API=import.meta.env.VITE_API_BASE_URL||'http://localhost:8080'
const today=new Date().toISOString().slice(0,10), currentMonth=today.slice(0,7)
const colors=['#9b8bd0','#6da5bd','#d5a46c','#78ad98','#c77f98','#9b9eae']
const money=n=>new Intl.NumberFormat('en-IN',{style:'currency',currency:'INR',maximumFractionDigits:0}).format(Number(n||0))
async function api(path,options={}){const r=await fetch(API+path,{headers:{'Content-Type':'application/json'},...options});if(!r.ok){let x=await r.json().catch(()=>({}));throw Error(x.error||`API error ${r.status}`)}return r.json()}
export default function App(){
 const [month,setMonth]=useState(currentMonth),[dash,setDash]=useState(null),[tx,setTx]=useState([]),[cats,setCats]=useState([]),[budgets,setBudgets]=useState([]),[insights,setInsights]=useState([]),[error,setError]=useState(''),[busy,setBusy]=useState(false)
 const [form,setForm]=useState({title:'',amount:'',type:'EXPENSE',categoryId:'',transactionDate:today,notes:''})
 const [budget,setBudget]=useState({categoryId:'',limitAmount:''}),[csvFile,setCsvFile]=useState(null),[csvMessage,setCsvMessage]=useState(''),[question,setQuestion]=useState(''),[answer,setAnswer]=useState('')
 async function load(){setError('');try{const [d,t,c,b,i]=await Promise.all([api('/api/dashboard?month='+month),api('/api/transactions'),api('/api/categories'),api('/api/budgets?month='+month),api('/api/insights')]);setDash(d);setTx(t);setCats(c);setBudgets(b);setInsights(i);if(c.length&&!form.categoryId){let x=c.find(v=>v.kind==='EXPENSE');setForm(f=>({...f,categoryId:String(x?.id||c[0].id)}));setBudget(f=>({...f,categoryId:String(x?.id||c[0].id)}))}}catch(e){setError(e.message+'. Check the backend and database setup.')}}
 useEffect(()=>{load()},[month])
 const filtered=cats.filter(c=>c.kind===form.type),expenseCats=cats.filter(c=>c.kind==='EXPENSE')
 async function addTx(e){e.preventDefault();setBusy(true);try{await api('/api/transactions',{method:'POST',body:JSON.stringify({...form,amount:Number(form.amount),categoryId:Number(form.categoryId)})});setForm(f=>({...f,title:'',amount:'',notes:''}));await load()}catch(e){setError(e.message)}finally{setBusy(false)}}
 async function removeTx(id){if(confirm('Delete this transaction?')){try{await api('/api/transactions/'+id,{method:'DELETE'});await load()}catch(e){setError(e.message)}}}
 async function saveBudget(e){e.preventDefault();setBusy(true);try{await api('/api/budgets',{method:'POST',body:JSON.stringify({categoryId:Number(budget.categoryId),month:month+'-01',limitAmount:Number(budget.limitAmount)})});setBudget(f=>({...f,limitAmount:''}));await load()}catch(e){setError(e.message)}finally{setBusy(false)}}
 async function ai(){setBusy(true);try{let x=await api('/api/insights/ai',{method:'POST'});if(x.mode==='ai')setInsights([{title:'Local AI spending summary',message:x.answer||'No summary returned.'}]);else setInsights(x.insights)}catch(e){setError(e.message)}finally{setBusy(false)}}
 async function importCsv(e){e.preventDefault();if(!csvFile)return;setBusy(true);setCsvMessage('');try{let fd=new FormData();fd.append('file',csvFile);let r=await fetch(API+'/api/import/csv',{method:'POST',body:fd});let x=await r.json();if(!r.ok)throw Error(x.message||'CSV import failed');setCsvMessage(`${x.message} Imported: ${x.imported}; skipped: ${x.skipped}.`);setCsvFile(null);await load()}catch(e){setCsvMessage(e.message)}finally{setBusy(false)}}
 async function askAssistant(e){e.preventDefault();if(!question.trim())return;setBusy(true);setAnswer('');try{let x=await api('/api/assistant/chat',{method:'POST',body:JSON.stringify({message:question})});setAnswer(x.answer)}catch(e){setAnswer(e.message)}finally{setBusy(false)}}
 return <main className="wrap">
  <header><div className="brand"><span><Wallet/></span>Fin<span>Sight</span></div><div className="tag">PERSONAL FINANCE INTELLIGENCE <button onClick={load}><RefreshCw size={15}/></button></div></header>
  <section className="hero"><div><small>YOUR MONEY, WITH MORE CLARITY</small><h1>Make sense of<br/><em>every rupee.</em></h1><p>Track transactions, understand spending patterns and make more intentional budget decisions.</p></div><label className="month">REPORTING MONTH<input type="month" value={month} onChange={e=>setMonth(e.target.value)}/></label></section>
  {error&&<div className="error">{error}</div>}
  <section className="metrics"><Metric title="Total income" value={dash?.income} icon={<TrendingUp/>}/><Metric title="Total expenses" value={dash?.expenses} icon={<TrendingDown/>}/><Metric title="Net balance" value={dash?.balance} icon={<Wallet/>}/></section>
  <section className="grid">
   <article className="card"><Heading eyebrow="SPENDING OVERVIEW" title="Where it goes"/>{dash?.categoryBreakdown?.length?<div className="chart"><ResponsiveContainer width="100%" height={230}><PieChart><Pie data={dash.categoryBreakdown} dataKey="amount" nameKey="category" innerRadius={60} outerRadius={90} paddingAngle={3}>{dash.categoryBreakdown.map((x,i)=><Cell key={x.category} fill={colors[i%colors.length]}/>)}</Pie><Tooltip formatter={money}/></PieChart></ResponsiveContainer><div className="legend">{dash.categoryBreakdown.map((x,i)=><div key={x.category}><span><i style={{background:colors[i%colors.length]}}/>{x.category}</span><b>{money(x.amount)}</b></div>)}</div></div>:<Empty>Add expense transactions to see your category breakdown.</Empty>}</article>
   <article className="card"><Heading eyebrow="SMART OBSERVATIONS" title="Spending insights"/><div className="insights">{insights.map((x,i)=><div className="insight" key={i}><b>✳ {x.title}</b><p>{x.message}</p></div>)}</div><button className="secondary" onClick={ai} disabled={busy}><Sparkles size={15}/> Generate AI summary</button><small className="hint">Local AI requires Ollama running with the configured model. Rule-based insights work as fallback.</small></article>
  </section>
  <section className="grid">
   <article className="card"><Heading eyebrow="TRANSACTION MANAGER" title="Add a transaction"/><form className="form" onSubmit={addTx}>
    <label className="wide">Description<input required placeholder="e.g. Monthly groceries" value={form.title} onChange={e=>setForm({...form,title:e.target.value})}/></label>
    <label>Amount (₹)<input required type="number" min="0.01" step="0.01" value={form.amount} onChange={e=>setForm({...form,amount:e.target.value})}/></label>
    <label>Type<select value={form.type} onChange={e=>{let t=e.target.value;setForm(f=>({...f,type:t,categoryId:String(cats.find(c=>c.kind===t)?.id||'')}))}}><option value="EXPENSE">Expense</option><option value="INCOME">Income</option></select></label>
    <label>Category<select required value={form.categoryId} onChange={e=>setForm({...form,categoryId:e.target.value})}>{filtered.map(c=><option key={c.id} value={c.id}>{c.name}</option>)}</select></label>
    <label>Date<input type="date" required value={form.transactionDate} onChange={e=>setForm({...form,transactionDate:e.target.value})}/></label>
    <label className="wide">Notes<input placeholder="Optional note" value={form.notes} onChange={e=>setForm({...form,notes:e.target.value})}/></label>
    <button className="primary wide" disabled={busy}><Plus size={16}/> Save transaction</button>
   </form></article>
   <article className="card"><Heading eyebrow="BUDGET PLANNER" title="Monthly limits"/><form className="form" onSubmit={saveBudget}>
    <label>Category<select value={budget.categoryId} onChange={e=>setBudget({...budget,categoryId:e.target.value})}>{expenseCats.map(c=><option key={c.id} value={c.id}>{c.name}</option>)}</select></label>
    <label>Limit (₹)<input type="number" min="1" required value={budget.limitAmount} onChange={e=>setBudget({...budget,limitAmount:e.target.value})}/></label>
    <button className="secondary wide" disabled={busy}>Save budget</button>
   </form><div className="budget-list">{budgets.map(b=>{let p=Math.min(100,Number(b.spent)/Number(b.limitAmount)*100);return <div key={b.id}><div className="budget-title"><b>{b.category}</b><span>{money(b.spent)} / {money(b.limitAmount)}</span></div><div className="bar"><i className={p>=100?'over':''} style={{width:p+'%'}}/></div><small>{Math.round(p)}% used</small></div>})}{!budgets.length&&<Empty>Set a monthly category limit to track your budget.</Empty>}</div></article>
  </section>
  <section className="grid">
   <article className="card"><Heading eyebrow="STATEMENT INGESTION" title="Import bank CSV"/><p className="supporting">Upload a CSV statement to parse transactions, normalise amounts and assign starter categories automatically.</p><form className="form" onSubmit={importCsv}><label className="wide">Bank statement (.csv)<input type="file" accept=".csv,text/csv" onChange={e=>setCsvFile(e.target.files?.[0]||null)}/></label><button className="primary wide" disabled={busy||!csvFile}>Import transactions</button></form>{csvMessage&&<p className="result">{csvMessage}</p>}<small className="hint">Use the sample CSV in the repository to try the import flow. Bank formats can differ.</small></article>
   <article className="card"><Heading eyebrow="FINANCIAL Q&A" title="Ask your AI assistant"/><p className="supporting">Ask questions about your recent transactions and spending patterns. Runs through Ollama on your machine. Start Ollama and download the configured model first.</p><form className="form" onSubmit={askAssistant}><label className="wide">Your question<input value={question} onChange={e=>setQuestion(e.target.value)} placeholder="Where am I spending the most this month?"/></label><button className="secondary wide" disabled={busy||!question.trim()}><Sparkles size={15}/> Ask FinSight</button></form>{answer&&<div className="assistant-answer">{answer}</div>}</article>
  </section>
  <article className="card transactions"><Heading eyebrow="YOUR ACTIVITY" title="Recent transactions"/>{tx.length?<div className="table-scroll"><table><thead><tr><th>TRANSACTION</th><th>CATEGORY</th><th>DATE</th><th>AMOUNT</th><th/></tr></thead><tbody>{tx.slice(0,10).map(t=><tr key={t.id}><td><b>{t.title}</b><small>{t.type}</small></td><td>{t.category}</td><td>{String(t.transactionDate).slice(0,10)}</td><td className={t.type==='INCOME'?'good':'bad'}>{t.type==='INCOME'?'+':'−'}{money(t.amount)}</td><td><button className="delete" onClick={()=>removeTx(t.id)}><Trash2 size={15}/></button></td></tr>)}</tbody></table></div>:<Empty>No transactions yet. Add your first one above.</Empty>}</article>
  <footer>FINSIGHT · PERSONAL FINANCE INTELLIGENCE · BUILT FOR CLARITY</footer>
 </main>
}
function Metric({title,value,icon}){return <article className="metric"><div>{title}<span>{icon}</span></div><strong>{money(value)}</strong><small>Selected month</small></article>}
function Heading({eyebrow,title}){return <div className="heading"><small>{eyebrow}</small><h2>{title}</h2></div>}
function Empty({children}){return <div className="empty">{children}</div>}
