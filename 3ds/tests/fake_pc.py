# A stand-in for the companion: answers the search and the hello, and writes down each new thing the console says.
import select, socket, struct, time

find = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
find.bind(('', 47801))
door = socket.socket()
door.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
door.bind(('', 47800))
door.listen()
states = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
states.bind(('', 0))
phone, last, count = None, None, 0
start = time.time()
def say(*what): print(f'{time.time() - start:6.2f}', *what, flush=True)

while True:
    ready, _, _ = select.select([s for s in (find, door, states, phone) if s], [], [])
    if find in ready:
        data, who = find.recvfrom(100)
        say('search', data, who[0])
        find.sendto(b'OGP-HERE 47800 FAKE-PC', who)
    if door in ready:
        phone, who = door.accept()
        say('call from', who[0])
    if phone in ready:
        data = phone.recv(200)
        if not data:
            say('hung up')
            phone = None
            continue
        say('hello', data.hex())
        port = states.getsockname()[1]
        phone.send(struct.pack('<HBBBHB4sB', 13, 1, 22, 0, port, 1, b'OGP\1', data[-1]) + bytes([8, 0, 1, 22, 2, 0, 0, 0]))
    if states in ready:
        data = states.recv(200)
        count += 1
        if data[6] == 1 and data[7:] != last:
            last = data[7:]
            say('state', [hex(struct.unpack('<H', last[:2])[0]), *struct.unpack('<4h2B', last[2:])], 'packets so far', count)
        elif data[6] not in (1, 17): say('type', data[6], data[7:].hex())
