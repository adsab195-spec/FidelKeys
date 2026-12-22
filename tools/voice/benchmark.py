"""Compatibility gate for candidate Amharic model; run on a networked PC."""
import argparse, json, pathlib, time
import numpy as np
import soundfile as sf
import sherpa_onnx
import cmvn
from huggingface_hub import snapshot_download
p=argparse.ArgumentParser(); p.add_argument('wav'); p.add_argument('--reference',default=''); a=p.parse_args()
root=pathlib.Path(snapshot_download('abdissa-png/amharic-asr-small',allow_patterns=['zipformer_s_leyu/onnx/*int8*','zipformer_s_leyu/tokenizer.json','*cmvn*']))/'zipformer_s_leyu'
files={}
for kind in ('encoder','decoder','joiner'):
    matches=list((root/'onnx').glob(f'*{kind}*int8*.onnx'))
    if len(matches)!=1: raise SystemExit(f'Cannot uniquely identify {kind}: {matches}')
    files[kind]=str(matches[0])
stats=[x for x in root.parent.rglob('*cmvn*') if x.suffix in ('.pt','.npz','.json')]
if len(stats)!=1: raise SystemExit(f'Need exactly one CMVN file, found {stats}')
patched=root/'encoder_cmvn.onnx'
cmvn.add_to_encoder(files['encoder'],patched,*cmvn.load_stats(stats[0]))
files['encoder']=str(patched)
print('Model graph bytes:',sum(pathlib.Path(x).stat().st_size for x in files.values()))
tok=json.loads((root/'tokenizer.json').read_text()); vocab=tok.get('model',{}).get('vocab')
if not isinstance(vocab,dict): raise SystemExit('Tokenizer requires custom conversion')
if not all(isinstance(i,int) for i in vocab.values()): raise SystemExit('Unsupported token IDs')
for t in tok.get('added_tokens',[]): vocab[t['content']]=t['id']
if len(set(vocab.values()))!=len(vocab): raise SystemExit('Duplicate token IDs')
tokens=root/'tokens.txt'; tokens.write_text(''.join(f'{k} {v}\n' for k,v in sorted(vocab.items(),key=lambda x:x[1])),encoding='utf8')
try:
    rec=sherpa_onnx.OnlineRecognizer.from_transducer(**files,tokens=str(tokens),num_threads=4,model_type='zipformer2')
except Exception as e: raise SystemExit(f'Not a drop-in sherpa model; custom export/frontend required: {e}')
audio,sr=sf.read(a.wav,dtype='float32',always_2d=True)
if sr!=16000: raise SystemExit('Use 16 kHz WAV')
stream=rec.create_stream(); start=time.perf_counter(); last=''
for chunk in np.array_split(audio.mean(axis=1),max(1,(len(audio)+1599)//1600)):
    stream.accept_waveform(sr,chunk)
    while rec.is_ready(stream): rec.decode_stream(stream)
    result=rec.get_result(stream)
    if result!=last: print(round(time.perf_counter()-start,3),result); last=result
stream.accept_waveform(sr,np.zeros(24000,dtype=np.float32)); stream.input_finished()
while rec.is_ready(stream): rec.decode_stream(stream)
result=rec.get_result(stream); elapsed=time.perf_counter()-start
print('Final:',result,'RTF:',elapsed/(len(audio)/sr),'Reference:',a.reference)
