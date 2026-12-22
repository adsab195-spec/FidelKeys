"""Download INT8 graphs and gate the pack on actual sherpa decoding before publishing."""
import argparse, json, pathlib, tempfile, zipfile
import numpy as np
import sherpa_onnx
from huggingface_hub import snapshot_download
p=argparse.ArgumentParser(); p.add_argument('output',type=pathlib.Path); a=p.parse_args()
root=pathlib.Path(snapshot_download('abdissa-png/amharic-asr-small',allow_patterns=['zipformer_s_leyu/onnx/*int8*','zipformer_s_leyu/tokenizer.json']))/'zipformer_s_leyu'
files={}
for kind in ('encoder','decoder','joiner'):
    matches=list((root/'onnx').glob(f'*{kind}*int8*.onnx'))
    if len(matches)!=1: raise SystemExit(f'Cannot uniquely identify {kind}: {matches}')
    files[kind]=matches[0]
tok=json.loads((root/'tokenizer.json').read_text()); vocab=tok.get('model',{}).get('vocab')
if not isinstance(vocab,dict): raise SystemExit('Tokenizer requires custom conversion')
vocab.update({t['content']:t['id'] for t in tok.get('added_tokens',[])})
if sorted(vocab.values())!=list(range(len(vocab))): raise SystemExit('Non-contiguous token IDs')
if any(not k or any(c.isspace() for c in k) for k in vocab): raise SystemExit('Whitespace token requires explicit tokenizer adaptation')
with tempfile.TemporaryDirectory() as tmp:
    tokens=pathlib.Path(tmp)/'tokens.txt'; tokens.write_text(''.join(f'{k} {v}\n' for k,v in sorted(vocab.items(),key=lambda x:x[1])),encoding='utf8')
    rec=sherpa_onnx.OnlineRecognizer.from_transducer(**{k:str(v) for k,v in files.items()},tokens=str(tokens),num_threads=2,model_type='zipformer2')
    stream=rec.create_stream()
    stream.accept_waveform(16000,np.zeros(48000,dtype=np.float32)); stream.input_finished()
    while rec.is_ready(stream): rec.decode_stream(stream)
    print('Smoke test:',rec.get_result(stream))
    a.output.parent.mkdir(parents=True,exist_ok=True)
    with zipfile.ZipFile(a.output,'w',zipfile.ZIP_DEFLATED) as z:
        for k,v in files.items(): z.write(v,k+'.onnx')
        z.write(tokens,'tokens.txt')
    print('Pack bytes:',a.output.stat().st_size)
