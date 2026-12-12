import React,{useLayoutEffect,useState} from 'react'
import {createRoot} from 'react-dom/client'
import {GlassButton} from './kit/glass-button'
import {GlassLens} from './kit/glass-lens'
import {GlassTabs} from './kit/glass-tabs'
import {GlassActionButton} from './kit/glass-action-button'
import {RangeSlider} from './kit/controls/RangeSlider'
import {Switch} from './kit/controls/Switch'
import {getGlassEngine} from './kit/engine'

type Props = {
  kind:'button'|'dock'|'hero'|'range'|'tabs'|'switch'
  items:string[]
  value:number
  dark:boolean
  rtl:boolean
  min:number
  max:number
  step:number
}
let channel: MessagePort | undefined
const tell=(msg:string)=>channel ? channel.postMessage(msg) : console.info('PodiumGlass/'+msg)
window.addEventListener('message',e=>{
  if(channel || e.data!=='podium' || e.ports.length!==1 || window.top!==window)return
  channel=e.ports[0]
  tell('mounted')
})
const root=createRoot(document.getElementById('root')!)
const paths=[
  'M2 11 12 2l10 9v10a1 1 0 0 1-1 1h-6v-8H9v8H3a1 1 0 0 1-1-1Z',
  'M2 4Q2 2 4 2H9Q11 2 11 4V9Q11 11 9 11H4Q2 11 2 9ZM13 4Q13 2 15 2H20Q22 2 22 4V9Q22 11 20 11H15Q13 11 13 9ZM2 15Q2 13 4 13H9Q11 13 11 15V20Q11 22 9 22H4Q2 22 2 20ZM13 15Q13 13 15 13H20Q22 13 22 15V20Q22 22 20 22H15Q13 22 13 20Z',
  'M10 12a2 2 0 1 0 4 0 2 2 0 1 0-4 0M8 8a6 6 0 0 0 0 8M16 8a6 6 0 0 1 0 8M5 5a10 10 0 0 0 0 14M19 5a10 10 0 0 1 0 14',
  'M7 1h10v2H7zM4 5h16v2H4zM2 11Q2 9 4 9H20Q22 9 22 11V20Q22 22 20 22H4Q2 22 2 20Z',
  'M2 10a8 8 0 1 0 16 0 8 8 0 1 0-16 0M16 16l6 6'
]
function Dock({items,value,dark}:Props){
  return <div role="tablist" className="dock relative isolate" aria-label="PodiumAir" data-glass-host="">
    <GlassLens value={String(value)}/>
    {items.map((label,i)=><button key={i} type="button" role="tab" aria-label={label}
      aria-selected={i===value} onClick={()=>tell('choose/'+i)}>
      {i===value&&<span data-glass-highlight="" className={'absolute inset-0 rounded-full '+(dark?'bg-neutral-700':'bg-white')}/>}
      <svg aria-hidden viewBox="0 0 24 24" fill={i===2||i===4?'none':'currentColor'}
        stroke="currentColor" strokeWidth={i===2||i===4?2.3:0.5} strokeLinecap="round" strokeLinejoin="round">
        <path d={paths[i]}/>
      </svg>
      <span className="tab-text">{label}</span>
    </button>)}
  </div>
}
function App(p:Props) {
  const [started,setStarted]=useState(false)
  useLayoutEffect(()=>{
    let frame=0, count=0
    const check=()=>{
      if((p.kind==='hero'||p.kind==='button')&&!document.querySelector('[data-glass-ready]')){
        if(++count<150)frame=requestAnimationFrame(check)
        else tell('unavailable')
      }else if(document.querySelector('canvas'))tell('ready')
      else tell('unavailable')
    }
    frame=requestAnimationFrame(()=>{frame=requestAnimationFrame(check)})
    return ()=>cancelAnimationFrame(frame)
  },[p.kind])
  const theme=p.dark?'dark':'light'
  switch(p.kind){
    case 'button':return <GlassButton size="lg" className={p.value?'standalone bg-[#3291ff] text-white':'standalone'} material={p.value ? 'tinted':'clear'} onClick={()=>tell('choose/0')}>{p.items[0]}</GlassButton>
    case 'dock':return <Dock {...p}/>
    case 'tabs':return <GlassTabs className="segment" aria-label={p.items.join(', ')} value={String(p.value)}
      options={p.items.map((label,i)=>({label,value:String(i)}))} onValueChange={i=>tell('choose/'+i)}/>
    case 'hero':return <div className="hero" onClick={e=>{if(!(e.target as Element).closest('button'))document.querySelector('button')?.click()}}>
      <div className="light" aria-hidden/><h1>{p.items[0]}</h1>
      <GlassActionButton size="md" material="clear" tint={.32} resetAfter={600} icon={<svg width="18" height="18" viewBox="0 0 24 24" fill="currentColor"><path d="M6 3v18l15-9z"/></svg>}
        onAction={()=>{if(!started){setStarted(true);window.setTimeout(()=>{tell('choose/0');setStarted(false)},300)}}}>
        {p.items[1]}
      </GlassActionButton>
    </div>
    case 'range':return <div className="range" role="group" aria-label={p.items[0]}>
      <RangeSlider value={p.value} min={p.min} max={p.max} step={p.step} theme={theme} label="" showValue={false} startIcon="none" endIcon="none" onChange={n=>tell('choose/'+n)}/>
    </div>
    case 'switch':return <Switch theme={theme} checked={p.value===1} label="" onChange={v=>tell('choose/'+Number(v))}/>
  }
}
window.addEventListener('webglcontextlost',()=>tell('unavailable'),true)
window.addEventListener('error',()=>tell('unavailable'))
window.addEventListener('unhandledrejection',()=>tell('unavailable'))
window.mountPodium=(p:Props)=>{
  document.documentElement.className=p.dark?'dark':''
  document.documentElement.dir=p.rtl?'rtl':'ltr'
  if(!getGlassEngine()){tell('unavailable');return}
  if (p.kind==='range'||p.kind==='switch'){
    requestAnimationFrame(()=>requestAnimationFrame(()=>{
      const key=p.kind==='range'?'slider':'switch'
      document.querySelector('[role='+key+'],input')?.setAttribute('aria-label',p.items[0])
    }))
  }
  root.render(<App key={p.kind} {...p}/>)
}
tell('mounted')
