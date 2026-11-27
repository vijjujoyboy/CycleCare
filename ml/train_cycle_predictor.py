import csv, json, math, os, random, struct

# ---------------- 1. Train on FedCycleData071012.csv ----------------
CSV_PATH = "/tmp/FedCycleData071012.csv"
with open(CSV_PATH, "r", encoding="utf-8-sig") as f:
    raw_rows = list(csv.DictReader(f))

def to_float(v, default=None):
    if v is None:
        return default
    s = v.strip()
    if not s:
        return default
    try:
        return float(s)
    except ValueError:
        return default

by_client = {}
for r in raw_rows:
    cid = r.get("ClientID", "").strip()
    if cid:
        by_client.setdefault(cid, []).append(r)

samples = []
DATASET_PRIOR_LUTEAL = 13.3

for cid, cl in sorted(by_client.items()):
    cl.sort(key=lambda r: int(to_float(r.get("CycleNumber"), 0)))
    hist_cycles, hist_menses, hist_bleeding, hist_luteals = [], [], [], []
    for row in cl:
        lc = to_float(row.get("LengthofCycle"))
        ov = to_float(row.get("EstimatedDayofOvulation"))
        foh = to_float(row.get("FirstDayofHigh"))
        tdof = to_float(row.get("TotalDaysofFertility"))
        lm = to_float(row.get("LengthofMenses"))
        mbi = to_float(row.get("MeanBleedingIntensity"))
        tms = to_float(row.get("TotalMensesScore"))

        if mbi is not None and 0.5 <= mbi <= 5.0:
            bleed = mbi
        elif tms is not None and lm is not None and lm > 0:
            bleed = min(3.5, max(1.0, tms / lm))
        else:
            bleed = 2.0

        if len(hist_cycles) >= 1 and lc is not None and ov is not None and foh is not None and tdof is not None:
            if 18 <= lc <= 60 and 7 <= ov <= lc - 6 and 4 <= foh <= ov and 2 <= tdof <= 15:
                prev1 = hist_cycles[-1]
                prev2 = hist_cycles[-2] if len(hist_cycles) >= 2 else prev1
                prev3 = hist_cycles[-3] if len(hist_cycles) >= 3 else (sum(hist_cycles) / len(hist_cycles))
                roll_mean = sum(hist_cycles) / len(hist_cycles)
                roll_std = math.sqrt(sum((c - roll_mean) ** 2 for c in hist_cycles) / len(hist_cycles)) if len(hist_cycles) >= 2 else 3.5
                recent_delta = prev1 - prev2
                prev_menses = hist_menses[-1] if hist_menses else 5.0
                prev_bleed = hist_bleeding[-1] if hist_bleeding else 2.0
                hist_norm = min(len(hist_cycles), 8) / 8.0
                prior_luteal = (sum(hist_luteals) / len(hist_luteals)) if hist_luteals else DATASET_PRIOR_LUTEAL

                x = [prev1, prev2, prev3, roll_mean, roll_std, recent_delta, prev_menses, prev_bleed, hist_norm, prior_luteal]
                y = [lc, ov, foh, tdof]
                samples.append((cid, x, y))

        if lc is not None and 15 <= lc <= 90:
            hist_cycles.append(lc)
        if lm is not None and 1 <= lm <= 15:
            hist_menses.append(lm)
        hist_bleeding.append(bleed)
        if lc is not None and ov is not None and 6 <= (lc - ov) <= 22:
            hist_luteals.append(lc - ov)

rng = random.Random(42)
unique_clients = sorted({c for c, _, _ in samples})
rng.shuffle(unique_clients)
split_idx = int(len(unique_clients) * 0.8)
train_clients = set(unique_clients[:split_idx])
train_data = [(x, y) for c, x, y in samples if c in train_clients]
val_data = [(x, y) for c, x, y in samples if c not in train_clients]

D_IN, D_H1, D_H2, D_OUT = 10, 24, 16, 4
means = [sum(x[j] for x, _ in train_data) / len(train_data) for j in range(D_IN)]
stds = [max(1e-4, math.sqrt(sum((x[j] - means[j]) ** 2 for x, _ in train_data) / len(train_data))) for j in range(D_IN)]

def norm_x(x):
    return [(x[j] - means[j]) / stds[j] for j in range(D_IN)]

train_norm = [(norm_x(x), y) for x, y in train_data]
val_norm = [(norm_x(x), y) for x, y in val_data]

def init_layer(in_dim, out_dim, seed):
    r = random.Random(seed)
    scale = math.sqrt(2.0 / in_dim)
    return [[r.gauss(0.0, scale) for _ in range(in_dim)] for _ in range(out_dim)], [0.0] * out_dim

W1, b1 = init_layer(D_IN, D_H1, 101)
W2, b2 = init_layer(D_H1, D_H2, 202)
W3, b3 = init_layer(D_H2, D_OUT, 303)
for k in range(D_OUT):
    b3[k] = sum(y[k] for _, y in train_data) / len(train_data)

def forward(x):
    h1_pre = [sum(W1[i][j] * x[j] for j in range(D_IN)) + b1[i] for i in range(D_H1)]
    h1 = [v if v > 0.0 else 0.0 for v in h1_pre]
    h2_pre = [sum(W2[i][j] * h1[j] for j in range(D_H1)) + b2[i] for i in range(D_H2)]
    h2 = [v if v > 0.0 else 0.0 for v in h2_pre]
    out = [sum(W3[i][j] * h2[j] for j in range(D_H2)) + b3[i] for i in range(D_OUT)]
    return h1_pre, h1, h2_pre, h2, out

params = [W1, b1, W2, b2, W3, b3]
m_state = [([[0.0]*len(r) for r in p] if isinstance(p[0], list) else [0.0]*len(p)) for p in params]
v_state = [([[0.0]*len(r) for r in p] if isinstance(p[0], list) else [0.0]*len(p)) for p in params]

lr, beta1, beta2, eps, l2_reg = 0.004, 0.9, 0.999, 1e-8, 1e-3
batch_size, epochs, step = 32, 260, 0
best_val_loss = float("inf")
best_weights = None

def eval_metrics(dataset):
    mae = [0.0]*D_OUT
    mse = 0.0
    for x, y in dataset:
        _, _, _, _, pred = forward(x)
        for k in range(D_OUT):
            d = pred[k] - y[k]
            mae[k] += abs(d)
            mse += d * d
    n = len(dataset)
    return mse / (n * D_OUT), [v / n for v in mae]

for epoch in range(1, epochs + 1):
    rng.shuffle(train_norm)
    for start in range(0, len(train_norm), batch_size):
        batch = train_norm[start:start+batch_size]
        bs = len(batch)
        gW1 = [[0.0]*D_IN for _ in range(D_H1)]
        gb1 = [0.0]*D_H1
        gW2 = [[0.0]*D_H1 for _ in range(D_H2)]
        gb2 = [0.0]*D_H2
        gW3 = [[0.0]*D_H2 for _ in range(D_OUT)]
        gb3 = [0.0]*D_OUT
        for x, y in batch:
            h1_pre, h1, h2_pre, h2, out = forward(x)
            dout = [(out[k] - y[k]) * 2.0 / D_OUT for k in range(D_OUT)]
            for k in range(D_OUT):
                gb3[k] += dout[k]
                for j in range(D_H2):
                    gW3[k][j] += dout[k] * h2[j]
            dh2 = [sum(dout[k] * W3[k][j] for k in range(D_OUT)) for j in range(D_H2)]
            dh2_pre = [dh2[i] if h2_pre[i] > 0.0 else 0.0 for i in range(D_H2)]
            for i in range(D_H2):
                gb2[i] += dh2_pre[i]
                for j in range(D_H1):
                    gW2[i][j] += dh2_pre[i] * h1[j]
            dh1 = [sum(dh2_pre[i] * W2[i][j] for i in range(D_H2)) for j in range(D_H1)]
            dh1_pre = [dh1[i] if h1_pre[i] > 0.0 else 0.0 for i in range(D_H1)]
            for i in range(D_H1):
                gb1[i] += dh1_pre[i]
                for j in range(D_IN):
                    gW1[i][j] += dh1_pre[i] * x[j]

        step += 1
        cur_lr = lr * (0.5 ** (epoch // 120))
        for p, g, m, v in zip(params, [gW1, gb1, gW2, gb2, gW3, gb3], m_state, v_state):
            if isinstance(p[0], list):
                for r_i in range(len(p)):
                    for c_i in range(len(p[0])):
                        grad = g[r_i][c_i] / bs + l2_reg * p[r_i][c_i]
                        m[r_i][c_i] = beta1 * m[r_i][c_i] + (1 - beta1) * grad
                        v[r_i][c_i] = beta2 * v[r_i][c_i] + (1 - beta2) * grad * grad
                        mh = m[r_i][c_i] / (1 - beta1 ** step)
                        vh = v[r_i][c_i] / (1 - beta2 ** step)
                        p[r_i][c_i] -= cur_lr * mh / (math.sqrt(vh) + eps)
            else:
                for r_i in range(len(p)):
                    grad = g[r_i] / bs
                    m[r_i] = beta1 * m[r_i] + (1 - beta1) * grad
                    v[r_i] = beta2 * v[r_i] + (1 - beta2) * grad * grad
                    mh = m[r_i] / (1 - beta1 ** step)
                    vh = v[r_i] / (1 - beta2 ** step)
                    p[r_i] -= cur_lr * mh / (math.sqrt(vh) + eps)

    val_mse, val_mae = eval_metrics(val_norm)
    if val_mse < best_val_loss:
        best_val_loss = val_mse
        best_weights = ([r[:] for r in W1], b1[:], [r[:] for r in W2], b2[:], [r[:] for r in W3], b3[:], val_mae)

W1, b1, W2, b2, W3, b3, best_val_mae = best_weights

# ---------------- 2. Minimal Spec-Exact FlatBuffer Builder ----------------
class FBBuilder:
    def __init__(self):
        self.buf = bytearray()

    def offset(self):
        return len(self.buf)

    def prep(self, size, additional_bytes=0):
        align_size = (len(self.buf) + additional_bytes)
        pad = (-align_size) % size
        if pad:
            self.buf = bytearray(pad) + self.buf

    def place_bytes(self, data: bytes, align=1):
        self.prep(align, len(data))
        self.buf = bytearray(data) + self.buf
        return len(self.buf)

    def create_byte_vector(self, data: bytes, align=16):
        # vector is [uint32 len][bytes...]
        # align data bytes to `align`, then prepend 4-byte length
        self.prep(align, len(data))
        self.buf = bytearray(data) + self.buf
        self.prep(4, 4)
        self.buf = bytearray(struct.pack("<I", len(data))) + self.buf
        return len(self.buf)

    def create_int32_vector(self, vals):
        raw = b"".join(struct.pack("<i", v) for v in vals)
        self.prep(4, len(raw) + 4)
        self.buf = bytearray(struct.pack("<I", len(vals)) + raw) + self.buf
        return len(self.buf)

    def create_offset_vector(self, offsets):
        # offsets are positions measured from end of buffer (self.offset())
        n = len(offsets)
        self.prep(4, 4 * (n + 1))
        # Write from last element to first
        for off in reversed(offsets):
            # uoffset relative to this element's position
            elem_pos = len(self.buf) + 4
            # wait: when prepending 4 bytes, new len(self.buf) becomes old + 4, so elem offset from start = total_len - elem_pos
            rel = elem_pos - off
            self.buf = bytearray(struct.pack("<I", rel)) + self.buf
        self.buf = bytearray(struct.pack("<I", n)) + self.buf
        return len(self.buf)

    def create_string(self, s: str):
        raw = s.encode("utf-8") + b"\x00"
        self.prep(4, len(raw) + 4)
        self.buf = bytearray(struct.pack("<I", len(s.encode("utf-8"))) + raw) + self.buf
        return len(self.buf)

    def create_table(self, num_fields: int, field_specs):
        """
        field_specs: list of (slot_idx, kind, value)
        kind in ('u8', 'i8', 'i32', 'u32', 'off', 'bool')
        """
        # Compute table body size
        body_items = []
        slot_offsets = {}
        # Sort fields so alignment stays clean (4-byte first, then 1-byte)
        size_map = {"u8": 1, "i8": 1, "bool": 1, "i32": 4, "u32": 4, "off": 4}
        ordered = sorted(field_specs, key=lambda x: -size_map[x[1]])
        # First pass: compute layout inside body (after 4-byte soffset to vtable)
        cur = 4
        for slot, kind, val in ordered:
            sz = size_map[kind]
            if cur % sz != 0:
                cur += sz - (cur % sz)
            slot_offsets[slot] = cur
            body_items.append((slot, kind, val, cur))
            cur += sz
        table_size = (cur + 3) // 4 * 4

        # Allocate table body (padded to 4 bytes)
        self.prep(4, table_size)
        body = bytearray(table_size)
        table_end = len(self.buf) + table_size  # position from end of buffer after prepending body

        for slot, kind, val, pos in body_items:
            if kind == "u8":
                struct.pack_into("<B", body, pos, val)
            elif kind == "i8":
                struct.pack_into("<b", body, pos, val)
            elif kind == "bool":
                struct.pack_into("<B", body, pos, 1 if val else 0)
            elif kind == "i32":
                struct.pack_into("<i", body, pos, val)
            elif kind == "u32":
                struct.pack_into("<I", body, pos, val)
            elif kind == "off":
                # val is target_pos from end; field_pos from end is (table_end - pos)
                rel = (table_end - pos) - val
                struct.pack_into("<I", body, pos, rel)

        # Now write vtable right BEFORE table body (lower memory address -> higher offset from end)
        vtable_size = 4 + 2 * num_fields
        vtable = bytearray(vtable_size)
        struct.pack_into("<HH", vtable, 0, vtable_size, table_size)
        for slot, _, _, pos in body_items:
            struct.pack_into("<H", vtable, 4 + 2 * slot, pos)

        # In our layout, vtable immediately precedes table_body -> soffset = table_pos - vtable_pos = +vtable_size!
        # Wait: let's place vtable AFTER prepending body, so vtable has HIGHER offset-from-end (lower address in final file)
        self.buf = body + self.buf
        table_pos_from_end = len(self.buf)
        self.prep(2, vtable_size)
        vtable_pos_from_end = len(self.buf) + vtable_size
        soffset = vtable_pos_from_end - table_pos_from_end  # positive: table_addr - vtable_addr
        struct.pack_into("<i", self.buf, 0, soffset)
        self.buf = vtable + self.buf
        return table_pos_from_end

    def finish(self, root_table_pos_from_end: int, file_identifier: bytes):
        assert len(file_identifier) == 4
        # Reserve 8 bytes at front: [uoffset_to_root][TFL3]
        self.prep(8, 8)
        total_len = len(self.buf) + 8
        root_addr = total_len - root_table_pos_from_end
        header = struct.pack("<I", root_addr) + file_identifier
        return bytes(header + self.buf)

def floats_to_bytes(arr):
    return b"".join(struct.pack("<f", float(x)) for x in arr)

def mat_to_bytes(mat):
    # row-major [out_dim, in_dim]
    return b"".join(struct.pack("<f", float(x)) for row in mat for x in row)

fb = FBBuilder()

# Buffers: index 0 MUST be empty Buffer
buf_empty = fb.create_table(3, [])
b_w1_data = fb.create_byte_vector(mat_to_bytes(W1))
buf_w1 = fb.create_table(3, [(0, "off", b_w1_data)])
b_b1_data = fb.create_byte_vector(floats_to_bytes(b1))
buf_b1 = fb.create_table(3, [(0, "off", b_b1_data)])
b_w2_data = fb.create_byte_vector(mat_to_bytes(W2))
buf_w2 = fb.create_table(3, [(0, "off", b_w2_data)])
b_b2_data = fb.create_byte_vector(floats_to_bytes(b2))
buf_b2 = fb.create_table(3, [(0, "off", b_b2_data)])
b_w3_data = fb.create_byte_vector(mat_to_bytes(W3))
buf_w3 = fb.create_table(3, [(0, "off", b_w3_data)])
b_b3_data = fb.create_byte_vector(floats_to_bytes(b3))
buf_b3 = fb.create_table(3, [(0, "off", b_b3_data)])
buffers_vec = fb.create_offset_vector([buf_empty, buf_w1, buf_b1, buf_w2, buf_b2, buf_w3, buf_b3])

# OperatorCode: FULLY_CONNECTED = 9
opcode_fc = fb.create_table(4, [
    (0, "i8", 9),
    (2, "i32", 1),
    (3, "i32", 9),
])
opcodes_vec = fb.create_offset_vector([opcode_fc])

# Tensors:
# 0: input [1, 10] buf=0
# 1: W1 [24, 10] buf=1
# 2: b1 [24] buf=2
# 3: h1 [1, 24] buf=0
# 4: W2 [16, 24] buf=3
# 5: b2 [16] buf=4
# 6: h2 [1, 16] buf=0
# 7: W3 [4, 16] buf=5
# 8: b3 [4] buf=6
# 9: output [1, 4] buf=0
def make_tensor(shape, buf_idx, name):
    sh_vec = fb.create_int32_vector(shape)
    nm_str = fb.create_string(name)
    # Tensor slots: 0=shape, 1=type(0=FLOAT32), 2=buffer, 3=name
    return fb.create_table(8, [
        (0, "off", sh_vec),
        (1, "i8", 0),
        (2, "u32", buf_idx),
        (3, "off", nm_str),
    ])

tensors = [
    make_tensor([1, D_IN], 0, "cycle_history_features"),
    make_tensor([D_H1, D_IN], 1, "fc1_weights"),
    make_tensor([D_H1], 2, "fc1_bias"),
    make_tensor([1, D_H1], 0, "fc1_relu"),
    make_tensor([D_H2, D_H1], 3, "fc2_weights"),
    make_tensor([D_H2], 4, "fc2_bias"),
    make_tensor([1, D_H2], 0, "fc2_relu"),
    make_tensor([D_OUT, D_H2], 5, "fc3_weights"),
    make_tensor([D_OUT], 6, "fc3_bias"),
    make_tensor([1, D_OUT], 0, "cycle_fertility_predictions"),
]
tensors_vec = fb.create_offset_vector(tensors)

# Operators: 3 FULLY_CONNECTED ops
def make_fc_op(in_idx, w_idx, b_idx, out_idx, activation):
    # FullyConnectedOptions: slot 0 = fused_activation_function (0=NONE, 1=RELU)
    opts = fb.create_table(5, [(0, "i8", activation)])
    in_vec = fb.create_int32_vector([in_idx, w_idx, b_idx])
    out_vec = fb.create_int32_vector([out_idx])
    # Operator slots: 0=opcode_index, 1=inputs, 2=outputs, 3=builtin_options_type(8=FullyConnectedOptions), 4=builtin_options
    return fb.create_table(11, [
        (0, "u32", 0),
        (1, "off", in_vec),
        (2, "off", out_vec),
        (3, "u8", 8),
        (4, "off", opts),
    ])

op1 = make_fc_op(0, 1, 2, 3, 1)  # RELU
op2 = make_fc_op(3, 4, 5, 6, 1)  # RELU
op3 = make_fc_op(6, 7, 8, 9, 0)  # NONE
ops_vec = fb.create_offset_vector([op1, op2, op3])

sg_inputs = fb.create_int32_vector([0])
sg_outputs = fb.create_int32_vector([9])
sg_name = fb.create_string("main")
subgraph = fb.create_table(6, [
    (0, "off", tensors_vec),
    (1, "off", sg_inputs),
    (2, "off", sg_outputs),
    (3, "off", ops_vec),
    (4, "off", sg_name),
])
subgraphs_vec = fb.create_offset_vector([subgraph])

desc_str = fb.create_string("CycleCare TFLite cycle & fertile window predictor trained on Marquette FedCycleData071012.csv")
# Model slots: 0=version(3), 1=operator_codes, 2=subgraphs, 3=description, 4=buffers
model = fb.create_table(10, [
    (0, "u32", 3),
    (1, "off", opcodes_vec),
    (2, "off", subgraphs_vec),
    (3, "off", desc_str),
    (4, "off", buffers_vec),
])

tflite_bytes = fb.finish(model, b"TFL3")
out_tflite = "app/src/main/assets/cycle_predictor.tflite"
with open(out_tflite, "wb") as f:
    f.write(tflite_bytes)

metadata = {
    "modelVersion": "tflite-fedcycle-mlp-v1",
    "datasetName": "Marquette University Natural Family Planning Dataset (FedCycleData071012.csv)",
    "datasetSource": "Fehring et al., e-Publications@Marquette / Marquette University",
    "totalCyclesInDataset": len(raw_rows),
    "uniqueParticipantsInDataset": len(by_client),
    "trainingSamples": len(train_data),
    "validationSamples": len(val_data),
    "architecture": "MLP [10 -> 24 (ReLU) -> 16 (ReLU) -> 4 (Linear)]",
    "validationMaeDays": {
        "cycleLength": round(best_val_mae[0], 2),
        "ovulationDay": round(best_val_mae[1], 2),
        "fertileStartDay": round(best_val_mae[2], 2),
        "fertileDurationDays": round(best_val_mae[3], 2),
    },
    "featureNames": [
        "prev1_cycle_len",
        "prev2_cycle_len",
        "prev3_cycle_len",
        "rolling_mean_cycle_len",
        "rolling_std_cycle_len",
        "recent_delta",
        "prev_menses_len",
        "mean_bleeding_score",
        "history_count_norm",
        "prior_luteal_len",
    ],
    "featureMeans": [round(m, 6) for m in means],
    "featureStds": [round(s, 6) for s in stds],
    "outputNames": [
        "predicted_cycle_length",
        "predicted_ovulation_day",
        "predicted_fertile_start_day",
        "predicted_fertile_duration_days",
    ],
}
out_meta = "app/src/main/assets/cycle_predictor_metadata.json"
with open(out_meta, "w", encoding="utf-8") as f:
    json.dump(metadata, f, indent=2)

print(f"Wrote {out_tflite} ({len(tflite_bytes)} bytes) and {out_meta}")
