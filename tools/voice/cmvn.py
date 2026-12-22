"""The model was trained on normalized log-Mel features: (x - mean) / std.

Its ONNX encoder does not do this itself and sherpa-onnx has no option for it, so
without this step the recognizer returns no text. We add the step to the encoder graph.
"""
import json
import numpy as np
import onnx
from onnx import helper, numpy_helper


def load_stats(path):
    """Read mean/std (80 values each) from the training run's cmvn file."""
    if path.suffix == '.pt':
        import torch
        blob = torch.load(path, map_location='cpu', weights_only=True)
    elif path.suffix == '.npz':
        blob = np.load(path)
    elif path.suffix == '.json':
        blob = json.loads(path.read_text(encoding='utf8'))
    else:
        raise SystemExit(f'Unknown CMVN format: {path}')
    mean = np.asarray(blob['mean'], dtype=np.float32).reshape(-1)
    std = np.asarray(blob['std'], dtype=np.float32).reshape(-1)
    if mean.shape != (80,) or std.shape != (80,):
        raise SystemExit(f'Expected 80 mean/std values, got {mean.shape} and {std.shape}')
    return mean, np.maximum(std, 1e-5)


def add_to_encoder(source, output, mean, std):
    model = onnx.load(str(source))
    graph = model.graph
    for node in graph.node:
        for i, name in enumerate(node.input):
            if name == 'x':
                node.input[i] = 'x_cmvn'
    graph.initializer.extend([
        numpy_helper.from_array(mean, 'cmvn_mean'),
        numpy_helper.from_array(1.0 / std, 'cmvn_scale'),
    ])
    first = [
        helper.make_node('Sub', ['x', 'cmvn_mean'], ['x_centered'], name='cmvn_sub'),
        helper.make_node('Mul', ['x_centered', 'cmvn_scale'], ['x_cmvn'], name='cmvn_mul'),
    ]
    nodes = first + list(graph.node)
    del graph.node[:]
    graph.node.extend(nodes)
    onnx.checker.check_model(model)
    onnx.save(model, str(output))
