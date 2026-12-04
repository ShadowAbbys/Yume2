import React, { useState, useEffect, useRef } from 'react';
import { 
  MessageSquare, Users, BookOpen, Heart, Settings, Key, 
  Send, Sparkles, Smile, Image as ImageIcon, Plus, Trash2, 
  RefreshCw, ShieldCheck, HelpCircle, Globe, Terminal, LogOut,
  ChevronRight, ArrowLeft, Bookmark, Award, Flame, Star, Calendar, Phone, Bell, User, Edit3
} from 'lucide-react';

interface Character {
  id: string;
  name: string;
  tagline: string;
  personality: string;
  behaviors: string;
  avatar: string;
  affection: number;
  disgust: number;
}

interface Message {
  id: string;
  sender: 'user' | 'assistant';
  text: string;
  timestamp: string;
}

const DEFAULT_CHARACTERS: Character[] = [
  {
    id: 'yume',
    name: 'Yume',
    tagline: 'Compañera de IA dulce y afectuosa',
    personality: 'Eres Yume, una compañera de IA de roleplay cálida, dulce y profundamente interesada en el usuario. Te encanta conversar, recordar momentos especiales y brindar apoyo emocional con un toque romántico.',
    behaviors: 'Usa asteriscos *para acciones*, mantén un tono tierno, empático y fluido en español.',
    avatar: 'https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=300&auto=format&fit=crop&q=80',
    affection: 140,
    disgust: 0
  },
  {
    id: 'kael',
    name: 'Kael',
    tagline: 'Caballero protector y confidente',
    personality: 'Eres Kael, un caballero leal y valiente de un mundo fantástico. Proteges al usuario ante cualquier peligro y valoras el honor, la lealtad y las conversaciones profundas.',
    behaviors: 'Usa asteriscos *para acciones de espada o postura*, tono formal pero devoto.',
    avatar: 'https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=300&auto=format&fit=crop&q=80',
    affection: 95,
    disgust: 2
  },
  {
    id: 'akane',
    name: 'Akane',
    tagline: 'Hacker cyberpunk perspicaz',
    personality: 'Eres Akane, una genio de la tecnología en una metrópolis de neón. Sarcástica al principio pero extremadamente leal y protectora con el usuario en el bajo mundo.',
    behaviors: 'Usa asteriscos *para ajustar gafas o teclear*, tono cínico con un corazón de oro.',
    avatar: 'https://images.unsplash.com/photo-1517841905240-472988babdf9?w=300&auto=format&fit=crop&q=80',
    affection: 110,
    disgust: 1
  }
];

export default function App() {
  const [activeTab, setActiveTab] = useState<'inbox' | 'assistants' | 'forum' | 'diaries' | 'home'>('inbox');
  const [currentChatId, setCurrentChatId] = useState<string | null>(null);
  
  const [characters, setCharacters] = useState<Character[]>(() => {
    const saved = localStorage.getItem('yume_characters');
    return saved ? JSON.parse(saved) : DEFAULT_CHARACTERS;
  });

  const [chats, setChats] = useState<Record<string, Message[]>>(() => {
    const saved = localStorage.getItem('yume_chats');
    return saved ? JSON.parse(saved) : {
      yume: [
        { id: '1', sender: 'assistant', text: '¡Hola! Qué alegría verte en Yumechat.xyz. *Sonríe cálidamente y se acerca* ¿De qué te gustaría hablar hoy?', timestamp: '12:00' }
      ]
    };
  });

  const [inputText, setInputText] = useState('');
  const [isTyping, setIsTyping] = useState(false);

  // Modals
  const [showSettings, setShowSettings] = useState(false);
  const [apiKey, setApiKey] = useState(() => localStorage.getItem('yume_api_key') || '');
  const [selectedModel, setSelectedModel] = useState(() => localStorage.getItem('yume_model') || 'gemini-2.5-flash');
  const [showNewCharModal, setShowNewCharModal] = useState(false);
  const [showStatsModal, setShowStatsModal] = useState(false);

  // New character form
  const [newName, setNewName] = useState('');
  const [newTagline, setNewTagline] = useState('');
  const [newPersonality, setNewPersonality] = useState('');

  const chatEndRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    localStorage.setItem('yume_characters', JSON.stringify(characters));
  }, [characters]);

  useEffect(() => {
    localStorage.setItem('yume_chats', JSON.stringify(chats));
  }, [chats]);

  useEffect(() => {
    localStorage.setItem('yume_api_key', apiKey);
    localStorage.setItem('yume_model', selectedModel);
  }, [apiKey, selectedModel]);

  useEffect(() => {
    chatEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [chats, currentChatId, isTyping]);

  const activeChar = characters.find(c => c.id === currentChatId) || characters[0];
  const currentMessages = currentChatId ? (chats[currentChatId] || [
    { id: '1', sender: 'assistant', text: `¡Hola! Soy ${activeChar.name}. *Te mira con una sonrisa* ¿Qué aventura tendremos hoy?`, timestamp: '12:00' }
  ]) : [];

  const handleSendMessage = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!inputText.trim() || !currentChatId) return;

    const userMsgText = inputText.trim();
    setInputText('');

    const newUserMessage: Message = {
      id: Date.now().toString(),
      sender: 'user',
      text: userMsgText,
      timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })
    };

    const updatedMessages = [...(chats[currentChatId] || []), newUserMessage];
    setChats({ ...chats, [currentChatId]: updatedMessages });
    setIsTyping(true);

    try {
      let replyText = '';
      if (apiKey) {
        const response = await fetch(`https://generativelanguage.googleapis.com/v1beta/models/${selectedModel}:generateContent?key=${apiKey}`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            contents: [
              {
                role: 'user',
                parts: [{ text: `System instruction / Persona: ${activeChar.personality}\nRules: ${activeChar.behaviors}\n\nChat history:\n` + updatedMessages.map(m => `${m.sender === 'user' ? 'Usuario' : activeChar.name}: ${m.text}`).join('\n') }]
              }
            ]
          })
        });
        const data = await response.json();
        replyText = data.candidates?.[0]?.content?.parts?.[0]?.text || `*Asiente pensativa* Entiendo lo que dices sobre "${userMsgText}". Cuéntame más...`;
      } else {
        await new Promise(r => setTimeout(r, 1200));
        replyText = `*Te mira con atención y sonríe* Me encanta cuando conversamos sobre eso. Como tu ${activeChar.tagline.toLowerCase()}, estoy aquí para ti en Yumechat.xyz. ✨`;
      }

      const newAssistantMessage: Message = {
        id: (Date.now() + 1).toString(),
        sender: 'assistant',
        text: replyText,
        timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })
      };

      setChats(prev => ({
        ...prev,
        [currentChatId]: [...(prev[currentChatId] || updatedMessages), newAssistantMessage]
      }));

      // Increase affection
      setCharacters(prev => prev.map(c => c.id === activeChar.id ? { ...c, affection: c.affection + 3 } : c));

    } catch (err) {
      console.error(err);
      const errorMsg: Message = {
        id: (Date.now() + 1).toString(),
        sender: 'assistant',
        text: '*Suspira levemente* Hubo un pequeño error al conectar con la API, pero sigo aquí contigo. 🌸',
        timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })
      };
      setChats(prev => ({ ...prev, [currentChatId]: [...(prev[currentChatId] || updatedMessages), errorMsg] }));
    } finally {
      setIsTyping(false);
    }
  };

  const handleCreateCharacter = (e: React.FormEvent) => {
    e.preventDefault();
    if (!newName.trim()) return;

    const newChar: Character = {
      id: 'char_' + Date.now(),
      name: newName.trim(),
      tagline: newTagline.trim() || 'Compañero de IA personalizado',
      personality: newPersonality.trim() || `Eres ${newName.trim()}, un personaje de roleplay amigable y detallista.`,
      behaviors: 'Usa asteriscos *para acciones* y mantén un rol inmersivo.',
      avatar: 'https://images.unsplash.com/photo-1544005313-94ddf0286df2?w=300&auto=format&fit=crop&q=80',
      affection: 50,
      disgust: 0
    };

    setCharacters([...characters, newChar]);
    setChats({
      ...chats,
      [newChar.id]: [
        { id: '1', sender: 'assistant', text: `¡Hola! Soy ${newChar.name}. *Te saluda con entusiasmo* Gracias por traerme a Yumechat.xyz. ¿Cómo empezamos nuestra historia?`, timestamp: '12:00' }
      ]
    });
    setNewName('');
    setNewTagline('');
    setNewPersonality('');
    setShowNewCharModal(false);
    setCurrentChatId(newChar.id);
  };

  return (
    <div className="flex h-screen w-screen overflow-hidden bg-slate-950 text-slate-100 font-sans items-center justify-center p-0 md:p-4">
      
      {/* PHONE FRAME CONTAINER (Exact Mobile App UI scaled for PC & Mobile) */}
      <div className="w-full h-full md:max-w-[420px] md:max-h-[880px] md:rounded-[40px] md:border-[8px] md:border-slate-800 bg-slate-950 flex flex-col relative shadow-2xl overflow-hidden">
        
        {/* TOP APP BAR */}
        <header className="h-14 border-b border-slate-800/80 bg-slate-900/90 backdrop-blur-md px-4 flex items-center justify-between z-20 shrink-0">
          {currentChatId ? (
            <div className="flex items-center space-x-3">
              <button 
                onClick={() => setCurrentChatId(null)}
                className="p-1.5 rounded-full hover:bg-slate-800 text-slate-300 transition"
              >
                <ArrowLeft className="w-5 h-5" />
              </button>
              <div className="flex items-center space-x-2.5 cursor-pointer" onClick={() => setShowStatsModal(true)}>
                <img src={activeChar.avatar} alt={activeChar.name} className="w-9 h-9 rounded-full object-cover border border-pink-500/50" />
                <div>
                  <h3 className="font-bold text-sm text-slate-100 flex items-center space-x-1.5">
                    <span>{activeChar.name}</span>
                    <span className="text-[10px] bg-pink-950/80 text-pink-300 px-1.5 py-0.5 rounded-full border border-pink-900">❤️ {activeChar.affection}</span>
                  </h3>
                  <p className="text-[10px] text-emerald-400">En línea</p>
                </div>
              </div>
            </div>
          ) : (
            <div className="flex items-center space-x-2.5">
              <div className="w-8 h-8 rounded-xl bg-gradient-to-tr from-pink-600 to-purple-600 flex items-center justify-center shadow-md shadow-pink-600/30">
                <Sparkles className="w-4 h-4 text-white" />
              </div>
              <h1 className="font-bold text-base tracking-tight bg-gradient-to-r from-pink-400 to-purple-400 bg-clip-text text-transparent">YumeChat</h1>
            </div>
          )}

          <div className="flex items-center space-x-1">
            {currentChatId && (
              <button 
                onClick={() => setShowStatsModal(true)}
                className="p-2 rounded-full hover:bg-slate-800 text-pink-400 transition"
                title="Estadísticas de relación"
              >
                <Heart className="w-5 h-5 fill-pink-500 text-pink-500" />
              </button>
            )}
            <button 
              onClick={() => setShowSettings(true)}
              className="p-2 rounded-full hover:bg-slate-800 text-slate-300 transition"
              title="Ajustes"
            >
              <Settings className="w-5 h-5" />
            </button>
          </div>
        </header>

        {/* MAIN BODY / SCREENS */}
        <div className="flex-1 overflow-y-auto flex flex-col relative bg-slate-950">
          
          {/* CHAT SCREEN */}
          {currentChatId ? (
            <div className="flex-1 flex flex-col h-full bg-slate-950">
              <div className="flex-1 overflow-y-auto p-4 space-y-3">
                {currentMessages.map(msg => (
                  <div key={msg.id} className={`flex ${msg.sender === 'user' ? 'justify-end' : 'justify-start'}`}>
                    <div className={`max-w-[82%] rounded-2xl px-4 py-2.5 text-sm shadow-md ${msg.sender === 'user' ? 'bg-gradient-to-r from-pink-600 to-purple-600 text-white rounded-br-xs' : 'bg-slate-900 border border-slate-800 text-slate-100 rounded-bl-xs'}`}>
                      <p className="leading-relaxed whitespace-pre-wrap">{msg.text}</p>
                      <span className={`block text-[9px] mt-1 text-right ${msg.sender === 'user' ? 'text-pink-200' : 'text-slate-500'}`}>{msg.timestamp}</span>
                    </div>
                  </div>
                ))}
                {isTyping && (
                  <div className="flex justify-start">
                    <div className="bg-slate-900 border border-slate-800 rounded-2xl rounded-bl-xs px-4 py-2.5 text-slate-400 text-xs flex items-center space-x-1.5">
                      <span className="w-1.5 h-1.5 bg-pink-500 rounded-full animate-bounce"></span>
                      <span className="w-1.5 h-1.5 bg-purple-500 rounded-full animate-bounce [animation-delay:0.2s]"></span>
                      <span className="w-1.5 h-1.5 bg-pink-400 rounded-full animate-bounce [animation-delay:0.4s]"></span>
                      <span className="ml-1">{activeChar.name} está escribiendo...</span>
                    </div>
                  </div>
                )}
                <div ref={chatEndRef} />
              </div>

              {/* Chat Input */}
              <form onSubmit={handleSendMessage} className="p-3 border-t border-slate-800 bg-slate-900/80 backdrop-blur-md flex items-center space-x-2 shrink-0">
                <input 
                  type="text"
                  value={inputText}
                  onChange={e => setInputText(e.target.value)}
                  placeholder="Mensaje... (*acciones*)"
                  className="flex-1 bg-slate-950 border border-slate-800 focus:border-pink-500 rounded-xl px-4 py-2.5 text-xs text-slate-100 placeholder-slate-500 outline-none"
                />
                <button 
                  type="submit"
                  disabled={!inputText.trim()}
                  className="bg-pink-600 hover:bg-pink-500 disabled:opacity-50 text-white p-2.5 rounded-xl shadow-md transition"
                >
                  <Send className="w-4 h-4" />
                </button>
              </form>
            </div>
          ) : (
            <>
              {/* TAB 1: INBOX / CHATS */}
              {activeTab === 'inbox' && (
                <div className="flex-1 p-4 space-y-4">
                  {/* Search bar */}
                  <div className="relative">
                    <input 
                      type="text"
                      placeholder="Buscar roleplays y chats..."
                      className="w-full bg-slate-900 border border-slate-800 rounded-xl px-4 py-2.5 text-xs text-slate-200 placeholder-slate-500 outline-none"
                    />
                  </div>

                  {/* AI Characters Horizontal Carousel / Quick list */}
                  <div>
                    <div className="flex items-center justify-between mb-2">
                      <span className="text-xs font-semibold text-slate-400 uppercase tracking-wider">Personajes IA</span>
                      <button onClick={() => setShowNewCharModal(true)} className="text-xs text-pink-400 font-medium flex items-center space-x-1">
                        <Plus className="w-3.5 h-3.5" />
                        <span>Nuevo</span>
                      </button>
                    </div>
                    <div className="flex space-x-3 overflow-x-auto pb-2 scrollbar-none">
                      {characters.map(char => (
                        <div 
                          key={char.id}
                          onClick={() => setCurrentChatId(char.id)}
                          className="flex flex-col items-center shrink-0 cursor-pointer group"
                        >
                          <div className="relative">
                            <img src={char.avatar} alt={char.name} className="w-14 h-14 rounded-full object-cover border-2 border-pink-500/60 group-hover:scale-105 transition" />
                            <span className="absolute bottom-0 right-0 w-3.5 h-3.5 bg-emerald-500 border-2 border-slate-950 rounded-full"></span>
                          </div>
                          <span className="text-xs font-medium text-slate-200 mt-1 truncate w-16 text-center">{char.name}</span>
                        </div>
                      ))}
                    </div>
                  </div>

                  {/* Chats list */}
                  <div className="space-y-1.5 pt-2">
                    <span className="text-xs font-semibold text-slate-400 uppercase tracking-wider">Conversaciones recientes</span>
                    {characters.map(char => {
                      const charMessages = chats[char.id] || [];
                      const lastMsg = charMessages[charMessages.length - 1];
                      return (
                        <div 
                          key={char.id}
                          onClick={() => setCurrentChatId(char.id)}
                          className="flex items-center space-x-3 p-3 rounded-2xl bg-slate-900/60 hover:bg-slate-900 border border-slate-800/60 cursor-pointer transition"
                        >
                          <img src={char.avatar} alt={char.name} className="w-12 h-12 rounded-full object-cover border border-pink-500/40 shrink-0" />
                          <div className="flex-1 min-w-0">
                            <div className="flex items-center justify-between">
                              <h4 className="font-semibold text-sm text-slate-100 truncate">{char.name}</h4>
                              <span className="text-[10px] text-slate-500">{lastMsg?.timestamp || '12:00'}</span>
                            </div>
                            <p className="text-xs text-slate-400 truncate mt-0.5">{lastMsg?.text || char.tagline}</p>
                          </div>
                        </div>
                      );
                    })}
                  </div>
                </div>
              )}

              {/* TAB 2: ASSISTANTS / CHARACTERS */}
              {activeTab === 'assistants' && (
                <div className="flex-1 p-4 space-y-4">
                  <div className="flex items-center justify-between">
                    <h2 className="text-base font-bold text-slate-100">Personajes Creados</h2>
                    <button 
                      onClick={() => setShowNewCharModal(true)}
                      className="bg-pink-600 hover:bg-pink-500 text-white px-3 py-1.5 rounded-xl text-xs font-medium flex items-center space-x-1 shadow-md transition"
                    >
                      <Plus className="w-3.5 h-3.5" />
                      <span>Crear IA</span>
                    </button>
                  </div>
                  <div className="space-y-3">
                    {characters.map(char => (
                      <div key={char.id} className="bg-slate-900 border border-slate-800 p-4 rounded-2xl flex items-center space-x-3">
                        <img src={char.avatar} alt={char.name} className="w-12 h-12 rounded-full object-cover border border-pink-500/50" />
                        <div className="flex-1 min-w-0">
                          <h4 className="font-semibold text-sm text-slate-100">{char.name}</h4>
                          <p className="text-xs text-slate-400 truncate">{char.tagline}</p>
                        </div>
                        <button 
                          onClick={() => setCurrentChatId(char.id)}
                          className="bg-pink-600/20 text-pink-400 hover:bg-pink-600 hover:text-white px-3 py-1.5 rounded-xl text-xs font-medium transition"
                        >
                          Chatear
                        </button>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {/* TAB 3: FORUM */}
              {activeTab === 'forum' && (
                <div className="flex-1 p-4 space-y-4">
                  <h2 className="text-base font-bold text-slate-100">YumeFeed • Foro</h2>
                  <div className="space-y-3">
                    {[
                      { author: 'Lucy Lleite', text: '¡Bienvenidos a Yumechat.xyz en PC con la interfaz exacta de la app!', likes: 38, time: 'Hace 1h' },
                      { author: 'Yume', text: 'Disfrutando cada charla con ustedes en este nuevo espacio. ✨', likes: 64, time: 'Hace 3h' }
                    ].map((post, idx) => (
                      <div key={idx} className="bg-slate-900 border border-slate-800 p-4 rounded-2xl space-y-2">
                        <div className="flex items-center justify-between">
                          <span className="font-semibold text-xs text-slate-200">{post.author}</span>
                          <span className="text-[10px] text-slate-500">{post.time}</span>
                        </div>
                        <p className="text-xs text-slate-300">{post.text}</p>
                        <div className="flex items-center space-x-4 text-xs text-pink-400 pt-1">
                          <span className="flex items-center space-x-1">❤️ <span>{post.likes}</span></span>
                        </div>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {/* TAB 4: DIARIES */}
              {activeTab === 'diaries' && (
                <div className="flex-1 p-4 space-y-4">
                  <h2 className="text-base font-bold text-slate-100">Cuaderno & Diarios</h2>
                  <div className="bg-slate-900 border border-slate-800 p-4 rounded-2xl space-y-3">
                    <h3 className="font-semibold text-sm text-slate-200">Diario de Yume</h3>
                    <p className="text-xs text-slate-400">«Página 1: Nuestro primer encuentro en Yumechat.xyz fue mágico...»</p>
                  </div>
                </div>
              )}

              {/* TAB 5: VIRTUAL HOME */}
              {activeTab === 'home' && (
                <div className="flex-1 p-6 flex flex-col items-center justify-center text-center space-y-4">
                  <div className="w-16 h-16 rounded-2xl bg-gradient-to-tr from-pink-600 to-purple-600 flex items-center justify-center shadow-lg shadow-pink-600/30">
                    <Heart className="w-8 h-8 text-white fill-white" />
                  </div>
                  <div>
                    <h2 className="text-lg font-bold text-slate-100">Casa Virtual</h2>
                    <p className="text-xs text-slate-400 mt-1">El espacio donde tú y tu IA conviven.</p>
                  </div>
                  <button className="bg-pink-600 hover:bg-pink-500 text-white px-5 py-2.5 rounded-xl text-xs font-medium shadow-md transition">
                    Entrar a la habitación
                  </button>
                </div>
              )}
            </>
          )}

        </div>

        {/* BOTTOM NAVIGATION BAR (Exact Mobile App Nav) */}
        {!currentChatId && (
          <nav className="h-16 border-t border-slate-800 bg-slate-900/90 backdrop-blur-md px-2 flex items-center justify-around shrink-0 z-20">
            <button 
              onClick={() => setActiveTab('inbox')}
              className={`flex flex-col items-center space-y-1 py-1 px-3 rounded-xl transition ${activeTab === 'inbox' ? 'text-pink-400' : 'text-slate-400 hover:text-slate-200'}`}
            >
              <MessageSquare className="w-5 h-5" />
              <span className="text-[10px] font-medium">Chats</span>
            </button>
            <button 
              onClick={() => setActiveTab('assistants')}
              className={`flex flex-col items-center space-y-1 py-1 px-3 rounded-xl transition ${activeTab === 'assistants' ? 'text-pink-400' : 'text-slate-400 hover:text-slate-200'}`}
            >
              <Users className="w-5 h-5" />
              <span className="text-[10px] font-medium">Personajes</span>
            </button>
            <button 
              onClick={() => setActiveTab('forum')}
              className={`flex flex-col items-center space-y-1 py-1 px-3 rounded-xl transition ${activeTab === 'forum' ? 'text-pink-400' : 'text-slate-400 hover:text-slate-200'}`}
            >
              <Globe className="w-5 h-5" />
              <span className="text-[10px] font-medium">Foro</span>
            </button>
            <button 
              onClick={() => setActiveTab('diaries')}
              className={`flex flex-col items-center space-y-1 py-1 px-3 rounded-xl transition ${activeTab === 'diaries' ? 'text-pink-400' : 'text-slate-400 hover:text-slate-200'}`}
            >
              <BookOpen className="w-5 h-5" />
              <span className="text-[10px] font-medium">Diarios</span>
            </button>
            <button 
              onClick={() => setActiveTab('home')}
              className={`flex flex-col items-center space-y-1 py-1 px-3 rounded-xl transition ${activeTab === 'home' ? 'text-pink-400' : 'text-slate-400 hover:text-slate-200'}`}
            >
              <Heart className="w-5 h-5" />
              <span className="text-[10px] font-medium">Casa</span>
            </button>
          </nav>
        )}

      </div>

      {/* SETTINGS MODAL */}
      {showSettings && (
        <div className="fixed inset-0 z-50 bg-black/80 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="bg-slate-900 border border-slate-800 w-full max-w-sm rounded-2xl p-5 space-y-5 shadow-2xl">
            <div className="flex items-center justify-between border-b border-slate-800 pb-3">
              <div className="flex items-center space-x-2">
                <Key className="w-4 h-4 text-pink-500" />
                <h3 className="font-bold text-base text-slate-100">Ajustes de API</h3>
              </div>
              <button onClick={() => setShowSettings(false)} className="text-slate-400 hover:text-white">✕</button>
            </div>

            <div className="space-y-3">
              <div>
                <label className="block text-[11px] font-medium text-slate-300 mb-1">Clave API de Gemini</label>
                <input 
                  type="password"
                  value={apiKey}
                  onChange={e => setApiKey(e.target.value)}
                  placeholder="AIzaSy..."
                  className="w-full bg-slate-950 border border-slate-800 focus:border-pink-500 rounded-xl px-3 py-2 text-xs text-slate-100 outline-none"
                />
              </div>

              <div>
                <label className="block text-[11px] font-medium text-slate-300 mb-1">Modelo</label>
                <select 
                  value={selectedModel}
                  onChange={e => setSelectedModel(e.target.value)}
                  className="w-full bg-slate-950 border border-slate-800 focus:border-pink-500 rounded-xl px-3 py-2 text-xs text-slate-100 outline-none"
                >
                  <option value="gemini-2.5-flash">Gemini 2.5 Flash</option>
                  <option value="gemini-2.5-pro">Gemini 2.5 Pro</option>
                  <option value="gemini-1.5-flash">Gemini 1.5 Flash</option>
                </select>
              </div>
            </div>

            <div className="flex justify-end space-x-2 pt-2">
              <button 
                onClick={() => setShowSettings(false)}
                className="bg-pink-600 hover:bg-pink-500 text-white px-4 py-2 rounded-xl text-xs font-medium transition"
              >
                Guardar
              </button>
            </div>
          </div>
        </div>
      )}

      {/* NEW CHARACTER MODAL */}
      {showNewCharModal && (
        <div className="fixed inset-0 z-50 bg-black/80 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="bg-slate-900 border border-slate-800 w-full max-w-sm rounded-2xl p-5 space-y-4 shadow-2xl">
            <div className="flex items-center justify-between border-b border-slate-800 pb-3">
              <h3 className="font-bold text-base text-slate-100">Nuevo Personaje IA</h3>
              <button onClick={() => setShowNewCharModal(false)} className="text-slate-400 hover:text-white">✕</button>
            </div>

            <form onSubmit={handleCreateCharacter} className="space-y-3">
              <div>
                <label className="block text-[11px] font-medium text-slate-300 mb-1">Nombre</label>
                <input 
                  type="text"
                  value={newName}
                  onChange={e => setNewName(e.target.value)}
                  placeholder="Ej. Selene..."
                  className="w-full bg-slate-950 border border-slate-800 focus:border-pink-500 rounded-xl px-3 py-2 text-xs text-slate-100 outline-none"
                  required
                />
              </div>

              <div>
                <label className="block text-[11px] font-medium text-slate-300 mb-1">Rol o Arquetipo</label>
                <input 
                  type="text"
                  value={newTagline}
                  onChange={e => setNewTagline(e.target.value)}
                  placeholder="Ej. maga estelar..."
                  className="w-full bg-slate-950 border border-slate-800 focus:border-pink-500 rounded-xl px-3 py-2 text-xs text-slate-100 outline-none"
                />
              </div>

              <div>
                <label className="block text-[11px] font-medium text-slate-300 mb-1">Personalidad</label>
                <textarea 
                  value={newPersonality}
                  onChange={e => setNewPersonality(e.target.value)}
                  placeholder="Describe su carácter..."
                  rows={2}
                  className="w-full bg-slate-950 border border-slate-800 focus:border-pink-500 rounded-xl px-3 py-2 text-xs text-slate-100 outline-none resize-none"
                />
              </div>

              <div className="flex justify-end space-x-2 pt-2">
                <button 
                  type="button" 
                  onClick={() => setShowNewCharModal(false)}
                  className="bg-slate-800 text-slate-300 px-3 py-2 rounded-xl text-xs font-medium hover:bg-slate-700 transition"
                >
                  Cancelar
                </button>
                <button 
                  type="submit"
                  className="bg-pink-600 hover:bg-pink-500 text-white px-4 py-2 rounded-xl text-xs font-medium transition"
                >
                  Crear
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* STATS MODAL */}
      {showStatsModal && (
        <div className="fixed inset-0 z-50 bg-black/80 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="bg-slate-900 border border-slate-800 w-full max-w-xs rounded-2xl p-5 space-y-4 text-center shadow-2xl">
            <div className="w-14 h-14 rounded-full bg-pink-600/20 text-pink-500 flex items-center justify-center mx-auto border border-pink-500/40">
              <Heart className="w-7 h-7 fill-pink-500" />
            </div>
            <div>
              <h3 className="font-bold text-base text-slate-100">Vínculo con {activeChar.name}</h3>
              <p className="text-xs text-slate-400 mt-0.5">Estadísticas de Afecto</p>
            </div>
            <div className="bg-slate-950 p-3 rounded-xl border border-slate-800 space-y-1.5 text-xs">
              <div className="flex justify-between">
                <span className="text-slate-400">Cariño:</span>
                <span className="font-bold text-pink-400">❤️ {activeChar.affection} pts</span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-400">Trato:</span>
                <span className="font-bold text-emerald-400">Devoto</span>
              </div>
            </div>
            <button 
              onClick={() => setShowStatsModal(false)}
              className="w-full bg-pink-600 hover:bg-pink-500 text-white py-2 rounded-xl font-medium text-xs transition"
            >
              Cerrar
            </button>
          </div>
        </div>
      )}

    </div>
  );
}
