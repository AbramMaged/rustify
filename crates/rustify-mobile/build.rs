fn main() {
    let proto_dir = "../rustify/src/connect";
    let proto_file = "../rustify/src/connect/wire.proto";
    println!("cargo:rerun-if-changed={proto_file}");
    protobuf_codegen::Codegen::new()
        .pure()
        .include(proto_dir)
        .input(proto_file)
        .cargo_out_dir("connect")
        .run_from_script();
}
